# Gerenciamento de tarefas e notificações

Projeto acadêmico em Java 21 e Spring Boot 3.3.5 que demonstra duas aplicações independentes: uma gerencia tarefas e a outra registra notificações relacionadas. A comunicação entre elas é síncrona, por HTTP/REST com JSON.

## Tecnologias

- Java 21, Spring Boot 3.3.5 e Maven.
- Spring Web, Spring Data JPA e Jakarta Bean Validation.
- H2 em arquivo (um banco independente por serviço).
- Java HTTP Client e Jackson para o envio de notificações.
- JUnit 5, Spring Test e MockMvc.
- Interface HTML, CSS e JavaScript servida pelo Task Service, com Bootstrap via CDN.
- Docker multi-stage: Maven/JDK 21 para compilação e JRE 21 para execução.

## Arquitetura e independência

`task-service` e `notification-service` são aplicações Spring Boot independentes. Cada uma tem sua classe `main`, `pom.xml`, API REST e configuração de banco H2. Nenhuma consulta nem compartilha o banco da outra; a integração ocorre somente por chamadas HTTP.

```mermaid
flowchart LR
    Browser["Navegador"]
    subgraph Task["Task Service"]
        UI["HTML/CSS/JavaScript"]
        TaskAPI["/api/tarefas"]
        TaskService["TaskService"]
        TaskDB[("H2 próprio: task-db")]
        UI --> TaskAPI --> TaskService --> TaskDB
    end
    subgraph Notification["Notification Service"]
        NotificationAPI["/api/notificacoes"]
        NotificationService["NotificationService"]
        NotificationDB[("H2 próprio: notification-db")]
        NotificationAPI --> NotificationService --> NotificationDB
    end
    Browser -->|"HTTP"| UI
    Browser -->|"GET JSON (CORS)"| NotificationAPI
    TaskService -->|"NotificationGateway / HTTP POST JSON"| NotificationAPI
```

### Camadas e responsabilidades

Nos dois serviços, Controllers recebem HTTP e delegam; Services coordenam as operações e regras da aplicação; Repositories acessam as entidades persistidas; Models representam os registros; DTOs definem e validam os dados de entrada.

- `TaskController` delega CRUD e conclusão a `TaskService`; `FrontendConfigController` expõe a URL usada pela interface.
- `TaskService` salva/atualiza/remove tarefas e solicita notificações na criação e na primeira conclusão.
- `NotificationController` delega cadastro e consultas a `NotificationService`.
- `TaskRepository` e `NotificationRepository` usam Spring Data JPA e cada um opera somente no banco do seu serviço.

### SRP, DIP e Adapter

O SRP está demonstrado pela separação das responsabilidades HTTP, aplicação, persistência, modelo, validação e integração. `TaskService` depende da abstração `NotificationGateway`, não do cliente HTTP: este é o DIP demonstrado no fluxo.

`HttpNotificationAdapter` implementa `NotificationGateway`, serializa `taskId` e `message` em JSON com Jackson e envia `POST /api/notificacoes` pelo Java HTTP Client. Uma resposta fora de 2xx, erro de E/S ou interrupção é registrada; a interrupção é restaurada. A falha da chamada não desfaz a tarefa já persistida. A comunicação permanece síncrona HTTP/REST; não há filas ou mensageria.

```mermaid
sequenceDiagram
    actor Browser as Navegador
    participant Task as Task Service
    participant Adapter as HttpNotificationAdapter
    participant Note as Notification Service
    Browser->>Task: POST /api/tarefas (JSON)
    Task->>Task: Persistir tarefa no H2 próprio
    Task->>Adapter: NotificationGateway.send(id, mensagem)
    Adapter->>Note: POST /api/notificacoes (JSON)
    Note->>Note: Validar e persistir no H2 próprio
    Note-->>Adapter: 201 Created ou falha HTTP/rede
    Adapter-->>Task: Registrar falha sem propagar indisponibilidade
    Task-->>Browser: 201 Created + tarefa
```

## Pastas

```text
arquitetura-microservicos/
├── task-service/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/br/com/academico/task/
│       │   ├── controller/  # TaskController, FrontendConfigController
│       │   ├── dto/         # TaskRequest
│       │   ├── model/       # Task
│       │   ├── notification/# NotificationGateway, HttpNotificationAdapter
│       │   ├── repository/ # TaskRepository
│       │   └── service/    # TaskService
│       ├── main/resources/  # application.properties e interface estática
│       └── test/            # integração e adapter HTTP
└── notification-service/
    ├── Dockerfile
    ├── pom.xml
    └── src/
        ├── main/java/br/com/academico/notification/
        │   ├── controller/
        │   ├── dto/
        │   ├── model/
        │   ├── repository/
        │   └── service/
        ├── main/resources/application.properties
        └── test/            # integração, validação e CORS
```

## APIs e validação

### Task Service

| Método | Endpoint | Resultado |
|---|---|---|
| `GET` | `/api/config` | URL do Notification Service para a interface |
| `POST` | `/api/tarefas` | Cria tarefa (`201`) |
| `GET` | `/api/tarefas` | Lista tarefas |
| `GET` | `/api/tarefas/{id}` | Consulta; `404` se ausente |
| `PUT` | `/api/tarefas/{id}` | Atualiza; `404` se ausente |
| `PATCH` | `/api/tarefas/{id}/concluir` | Conclui; `404` se ausente |
| `DELETE` | `/api/tarefas/{id}` | Remove (`204`); `404` se ausente |

`TaskRequest` exige título não vazio de até 120 caracteres; a descrição pode ter até 1000 caracteres.

### Notification Service

| Método | Endpoint | Resultado |
|---|---|---|
| `POST` | `/api/notificacoes` | Cadastra notificação (`201`) |
| `GET` | `/api/notificacoes` | Lista da mais recente para a mais antiga |
| `GET` | `/api/notificacoes/{id}` | Consulta; `404` se ausente |

`NotificationRequest` exige `taskId` positivo e `message` não vazia de até 500 caracteres. Dados que falham Bean Validation resultam em `400 Bad Request`.

O `POST` de tarefa armazena primeiro a tarefa e depois chama o outro serviço. A conclusão também persiste antes da chamada e só notifica a primeira conclusão. Como a comunicação é síncrona, a requisição pode aguardar o Notification Service; se a notificação falhar, a tarefa permanece salva.

## Execução local

Pré-requisitos: JDK 21 e Maven. Abra dois terminais na raiz do repositório:

```powershell
cd notification-service
mvn spring-boot:run
```

```powershell
cd task-service
mvn spring-boot:run
```

A interface fica em `http://localhost:8081`, a API de tarefas em `http://localhost:8081/api/tarefas` e a API de notificações em `http://localhost:8082/api/notificacoes`. O navegador consulta notificações diretamente; em ambiente local o CORS permite exatamente `http://localhost:8081`.

### Executar os testes

Execute separadamente dentro de cada projeto:

```powershell
cd task-service
mvn test
```

```powershell
cd notification-service
mvn test
```

Os testes cobrem CRUD, dados inválidos, `404`, configuração da URL, serialização/envio HTTP, indisponibilidade sem perda da tarefa, cadastro/consulta de notificações e CORS local e de produção. Os testes usam bancos H2 em memória; não requerem que o outro serviço esteja executando.

## Configuração

Valores locais são os padrões. `PORT` tem prioridade para as portas definidas pelo Render; `SERVER_PORT` é alternativa, seguido da porta padrão.

| Variável | Serviço | Padrão / uso |
|---|---|---|
| `PORT` | Ambos | Injetada pelo Render; tem prioridade |
| `SERVER_PORT` | Ambos | Alternativa; `8081` no Task Service e `8082` no Notification Service |
| `NOTIFICATION_SERVICE_URL` | Task Service | `http://localhost:8082/api/notificacoes` |
| `NOTIFICATION_SERVICE_CONNECT_TIMEOUT` | Task Service | `10s` |
| `NOTIFICATION_SERVICE_REQUEST_TIMEOUT` | Task Service | `90s`, permite aguardar serviço gratuito em inicialização |
| `TASK_SERVICE_ORIGIN` | Notification Service | `http://localhost:8081`; origem exata permitida no CORS |
| `TASK_DATABASE_URL` | Task Service | `jdbc:h2:file:./data/task-db` |
| `NOTIFICATION_DATABASE_URL` | Notification Service | `jdbc:h2:file:./data/notification-db` |

`TASK_SERVICE_ORIGIN` aceita uma única origem, sem curinga. O navegador não consegue distinguir sempre, via `fetch`, uma falha de rede de uma resposta bloqueada por CORS: ambas podem ser expostas como erro de rede. A interface indica a possibilidade de CORS e registra o erro no console; use também o console/Network do navegador para o diagnóstico definitivo.

## Deploy no Render

Crie dois Web Services Docker independentes apontando para este repositório. Defina o **Root Directory** como a pasta do serviço e o **Dockerfile Path** como `Dockerfile`:

| Serviço | Root Directory | Dockerfile Path |
|---|---|---|
| Task Service | `task-service` | `Dockerfile` |
| Notification Service | `notification-service` | `Dockerfile` |

Os Dockerfiles compilam com Maven e JDK 21 na etapa de build, empacotam o JAR Spring Boot e executam esse JAR em uma imagem Eclipse Temurin JRE 21. Não é necessário instalar Maven na máquina do Render. A aplicação prioriza a variável `PORT` injetada pela plataforma.

Configure estas variáveis no Render:

| Serviço | Variável | Valor |
|---|---|---|
| Task Service | `NOTIFICATION_SERVICE_URL` | `https://notification-service-2qwj.onrender.com/api/notificacoes` |
| Notification Service | `TASK_SERVICE_ORIGIN` | `https://task-service-91x8.onrender.com` |

Não adicione barra final em `TASK_SERVICE_ORIGIN`. Confirme os domínios públicos atribuídos pelo Render e atualize os valores se eles mudarem. Ambos os serviços podem iniciar individualmente; para a integração completa, precisam estar publicados e a URL de notificação apontar para o Notification Service.

### Persistência no plano gratuito

H2 usa arquivos em `./data` por padrão, mas o sistema de arquivos do serviço gratuito Render não oferece persistência garantida entre reinicializações e deploys. Portanto, os dados podem ser perdidos. Cada serviço mantém seu banco isolado; esta configuração não substitui armazenamento persistente e não implica uso de banco externo.

## Limitações e melhorias futuras

- Notificações usam chamada síncrona; o timeout de 90 segundos permite tempo de inicialização, mas pode aumentar a latência da requisição de tarefa.
- Se a chamada HTTP falhar depois que a tarefa é salva, a notificação não é reenviada automaticamente. Não há fila nem outbox.
- H2 em arquivo no armazenamento gratuito Render não garante durabilidade.
- Um armazenamento persistente por serviço, mecanismo explícito de repetição/outbox e observabilidade/health checks podem ser avaliados futuramente, sem compartilhar bancos.
- Não há autenticação/autorização implementada.

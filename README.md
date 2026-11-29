# Sistema de Gerenciamento de Tarefas e Notificações

Aplicação acadêmica construída em Java e Spring Boot para cadastrar, consultar, editar, concluir e excluir tarefas, além de registrar avisos sobre a criação e conclusão delas.

O problema resolvido é organizar tarefas em uma aplicação web simples e demonstrar, na prática, como dois microserviços independentes podem cooperar por meio de HTTP. O sistema mostra uma funcionalidade de domínio — o gerenciamento de tarefas — separada da funcionalidade de registro das notificações.

## Tecnologias utilizadas

| Tecnologia | Função no projeto |
|---|---|
| Java 21 | Linguagem usada pelos dois serviços |
| Spring Boot 3.3.5 | Configuração e execução das aplicações independentes |
| Spring Web | Exposição das APIs REST e dos recursos estáticos da interface |
| Spring Data JPA | Repositórios e persistência das entidades |
| Bean Validation | Validação dos dados recebidos nos DTOs |
| Maven | Compilação, gerenciamento das dependências e execução dos testes |
| Banco H2 | Banco relacional em arquivo usado por cada microserviço |
| Java HTTP Client | Envio das requisições HTTP feitas pelo `HttpNotificationAdapter` |
| HTML, CSS e JavaScript | Interface web servida pelo Task Service |
| Bootstrap | Estilos visuais básicos da interface |
| JUnit e Spring Test | Testes de integração e testes do Adapter |

## Arquitetura geral

O projeto é dividido em duas aplicações Spring Boot independentes:

- **Task Service** (`task-service`): gerencia o ciclo de vida das tarefas. Contém a API REST, a persistência das tarefas e uma interface web estática.
- **Notification Service** (`notification-service`): recebe, persiste e consulta notificações relacionadas às tarefas.

Cada serviço possui seu próprio processo, porta, projeto Maven e banco H2. Não há acesso direto de um serviço ao banco do outro.

```mermaid
flowchart LR
    Browser["Navegador"]

    subgraph Task["Task Service - porta 8081"]
        TWeb["Interface HTML/CSS/JavaScript"]
        TAPI["API /api/tarefas"]
        TDB[("H2 task-db")]
        TWeb --- TAPI
        TAPI --> TDB
    end

    subgraph Notification["Notification Service - porta 8082"]
        NAPI["API /api/notificacoes"]
        NDB[("H2 notification-db")]
        NAPI --> NDB
    end

    Browser -->|"HTTP"| TWeb
    TAPI -->|"POST JSON"| NAPI
    Browser -->|"Consulta diretamente"| NAPI
```

## Estrutura do projeto

```text
arquitetura-microservicos/
├── README.md
├── task-service/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/br/com/academico/task/
│       │   │   ├── TaskApplication.java
│       │   │   ├── controller/
│       │   │   │   ├── FrontendConfigController.java
│       │   │   │   └── TaskController.java
│       │   │   ├── dto/
│       │   │   │   └── TaskRequest.java
│       │   │   ├── model/
│       │   │   │   └── Task.java
│       │   │   ├── notification/
│       │   │   │   ├── NotificationGateway.java
│       │   │   │   └── HttpNotificationAdapter.java
│       │   │   ├── repository/
│       │   │   │   └── TaskRepository.java
│       │   │   └── service/
│       │   │       └── TaskService.java
│       │   └── resources/
│       │       ├── application.properties
│       │       └── static/
│       │           ├── index.html
│       │           ├── styles.css
│       │           └── app.js
│       └── test/java/br/com/academico/task/
│           └── TaskServiceIntegrationTest.java
└── notification-service/
    ├── pom.xml
    └── src/
        ├── main/
        │   ├── java/br/com/academico/notification/
        │   │   ├── NotificationApplication.java
        │   │   ├── controller/
        │   │   │   └── NotificationController.java
        │   │   ├── dto/
        │   │   │   └── NotificationRequest.java
        │   │   ├── model/
        │   │   │   └── Notification.java
        │   │   ├── repository/
        │   │   │   └── NotificationRepository.java
        │   │   └── service/
        │   │       └── NotificationService.java
        │   └── resources/
        │       └── application.properties
        └── test/java/br/com/academico/notification/
            └── NotificationServiceIntegrationTest.java
```

- **Application**: `TaskApplication` e `NotificationApplication` iniciam o Spring Boot em cada aplicação.
- **Controller**: recebe requisições HTTP, faz o vínculo com os DTOs e chama o Service.
- **Service**: concentra as regras e coordena repositórios e integração externa.
- **Repository**: usa Spring Data JPA para persistir e consultar entidades.
- **Model**: representa as entidades `Task` e `Notification` e seus atributos persistidos.
- **DTO**: `TaskRequest` e `NotificationRequest` representam os dados de entrada e suas validações.
- **Notification/Adapter**: contém a abstração `NotificationGateway` e a implementação HTTP `HttpNotificationAdapter`, usada apenas pelo Task Service.
- **Resources**: contém as configurações das aplicações e, no Task Service, os arquivos da interface web.

## Arquitetura em camadas

Nos dois serviços, o fluxo principal segue a separação **Controller → Service → Repository → Model**:

```mermaid
flowchart LR
    HTTP["Requisição HTTP"] --> Controller
    Controller -->|"DTO"| Service
    Service -->|"Entidade"| Repository
    Repository -->|"JPA"| Model
    Model -->|"Resultado"| Service
    Service --> Controller
    Controller -->|"Resposta HTTP/JSON"| HTTP
```

No Task Service:

1. `TaskController` recebe `/api/tarefas`.
2. `TaskRequest` valida título e descrição antes da chamada.
3. `TaskService` cria, altera, conclui, consulta ou remove a tarefa.
4. `TaskRepository` executa a persistência por meio de Spring Data JPA.
5. `Task` representa o registro da tabela `tasks`.

No Notification Service:

1. `NotificationController` recebe `/api/notificacoes`.
2. `NotificationRequest` valida `taskId` e `message`.
3. `NotificationService` cria e consulta notificações.
4. `NotificationRepository` persiste os dados e ordena a consulta pela data de criação.
5. `Notification` representa o registro da tabela `notifications`.

## Comunicação entre os serviços

A comunicação é síncrona e usa HTTP/REST com JSON.

O cadastro de uma tarefa inicia no navegador:

1. O formulário usa `POST /api/tarefas` no Task Service.
2. `TaskController` entrega o `TaskRequest` a `TaskService`.
3. `TaskService` salva primeiro a tarefa em `TaskRepository`.
4. Depois, `HttpNotificationAdapter` envia `POST /api/notificacoes` ao Notification Service.
5. O JSON enviado contém `taskId` e `message`, por exemplo:

```json
{
  "taskId": 1,
  "message": "Tarefa criada: Estudar arquitetura"
}
```

6. `NotificationController` valida o JSON e `NotificationService` salva o registro.
7. O Notification Service responde com HTTP `201 Created` e a própria notificação em JSON.

Quando uma tarefa ainda não concluída recebe `PATCH /api/tarefas/{id}/concluir`, o mesmo fluxo é usado: o Task Service altera o estado da entidade, persiste e envia a mensagem `Tarefa concluída: <título>`. Uma segunda conclusão não envia outra notificação porque `Task.complete()` retorna `false` quando a tarefa já estava concluída.

```mermaid
sequenceDiagram
    actor Navegador
    participant Task as Task Service :8081
    participant Adapter as HttpNotificationAdapter
    participant Notification as Notification Service :8082

    Navegador->>Task: POST /api/tarefas
    Task->>Task: Salvar Task no banco próprio
    Task->>Adapter: send(taskId, message)
    Adapter->>Notification: POST /api/notificacoes<br/>JSON
    Notification->>Notification: Validar e salvar Notification
    Notification-->>Adapter: 201 Created
    Adapter-->>Task: Concluído ou falha registrada no log
    Task-->>Navegador: 201 Created + tarefa
```

Se o Notification Service estiver indisponível, o Adapter registra a falha e não lança uma exceção que cancele o cadastro da tarefa. O mesmo vale para timeout, interrupção ou resposta HTTP não sucessiva. Assim, a tarefa já salva continua disponível no Task Service. Por outro lado, a interface mostra “Serviço de notificações indisponível” quando não consegue consultar `GET /api/notificacoes`.

## Aplicação do SOLID

### SRP — Single Responsibility Principle

O SRP significa que uma classe deve ter uma responsabilidade principal e um motivo claro para mudar. Ele foi aplicado em ambos os microserviços dividindo entradas HTTP, regras de aplicação, persistência e entidades.

- `TaskController` e `NotificationController` cuidam da camada HTTP.
- `TaskService` coordena o domínio das tarefas e `NotificationService` coordena o domínio das notificações.
- `TaskRepository` e `NotificationRepository` cuidam do acesso aos dados por meio do Spring Data JPA.
- `Task` e `Notification` representam os dados e os métodos de domínio persistidos.
- `TaskRequest` e `NotificationRequest` representam entradas validadas pela API.
- `HttpNotificationAdapter` concentra a tradução de uma chamada de domínio para uma requisição HTTP.

Essa divisão facilita a leitura do fluxo, permite alterar persistência ou transporte sem misturar essas responsabilidades na mesma classe e reduz o efeito de mudanças em uma camada sobre as demais.

## Design Pattern: Adapter

O padrão Adapter permite que o Task Service use uma interface esperada pelo seu domínio mesmo quando a implementação real precisa conversar com outro sistema.

Neste projeto:

- `NotificationGateway` é a interface de abstração do domínio.
- Ela define o método `send(Long taskId, String message)`.
- `HttpNotificationAdapter` implementa essa interface.
- `HttpNotificationAdapter` converte os dados em JSON, monta uma requisição HTTP com `Content-Type: application/json`, envia o `POST` e trata erros.
- `TaskService` depende de `NotificationGateway`, não da implementação HTTP concreta.

O problema resolvido é evitar que regras de criação e conclusão de tarefas tenham conhecimento direto dos detalhes do cliente HTTP. O Adapter adapta uma chamada simples de notificação para o formato exigido pelo Notification Service.

## Bancos de dados H2

Os bancos são independentes:

| Serviço | Banco padrão | Tabelas |
|---|---|---|
| Task Service | `jdbc:h2:file:./data/task-db` | `tasks` |
| Notification Service | `jdbc:h2:file:./data/notification-db` | `notifications` |

Ambos usam o driver H2, usuário `sa`, senha vazia e `spring.jpa.hibernate.ddl-auto=update`. O H2 em arquivo torna os dados persistentes entre reinicializações do processo, desde que o diretório de trabalho seja o mesmo.

O modo em arquivo usa o diretório `data` dentro do serviço de onde o processo foi iniciado. Os bancos não são compartilhados e não existe chave estrangeira ou consulta JPA entre os bancos dos dois serviços.

## Como executar no Windows

### Pré-requisitos

- JDK 21 instalado e disponível no `PATH`.
- Maven instalado e disponível no `PATH`.
- Dois terminais do PowerShell ou Prompt de Comando.
- Portas `8081` e `8082` livres.

### Opção 1: iniciar pelo Maven

No primeiro terminal:

```powershell
cd notification-service
mvn spring-boot:run
```

No segundo terminal:

```powershell
cd task-service
mvn spring-boot:run
```

Execute os comandos a partir da pasta raiz `arquitetura-microservicos`.

### Opção 2: empacotar e executar JAR

Em dois terminais separados:

```powershell
cd notification-service
mvn package
java -jar target\notification-service-1.0.0.jar
```

```powershell
cd task-service
mvn package
java -jar target\task-service-1.0.0.jar
```

### URLs locais

| Recurso | URL |
|---|---|
| Interface web | http://localhost:8081 |
| API de tarefas | http://localhost:8081/api/tarefas |
| Configuração da URL de notificações | http://localhost:8081/api/config |
| API de notificações | http://localhost:8082/api/notificacoes |

A interface e a API de tarefas usam a porta `8081`. A API de notificações usa a porta `8082`.

### Variáveis de configuração

| Variável | Serviço | Valor padrão |
|---|---|---|
| `SERVER_PORT` | Ambos | `8081` no Task Service; `8082` no Notification Service |
| `TASK_DATABASE_URL` | Task Service | `jdbc:h2:file:./data/task-db` |
| `NOTIFICATION_DATABASE_URL` | Notification Service | `jdbc:h2:file:./data/notification-db` |
| `NOTIFICATION_SERVICE_URL` | Task Service | `http://localhost:8082/api/notificacoes` |
| `TASK_SERVICE_ORIGIN` | Notification Service | `http://localhost:8081` |

Exemplo no Windows para alterar temporariamente a URL usada pelo Task Service:

```powershell
$env:NOTIFICATION_SERVICE_URL="http://localhost:8082/api/notificacoes"
mvn spring-boot:run
```

### Executar os testes Maven

Em terminais ou diretórios separados:

```powershell
cd notification-service
mvn test
```

```powershell
cd task-service
mvn test
```

Os testes existentes verificam CRUD e falha de notificação no Task Service, envio HTTP pelo Adapter e registro/consulta no Notification Service. Não há um Maven multi-módulo na raiz; os testes devem ser executados em cada projeto.

## Endpoints REST

### Task Service — porta 8081

| Método | Rota | Descrição |
|---|---|---|
| `GET` | `/api/config` | Retorna a URL configurada do Notification Service para a interface |
| `POST` | `/api/tarefas` | Cadastra uma tarefa |
| `GET` | `/api/tarefas` | Lista todas as tarefas |
| `GET` | `/api/tarefas/{id}` | Consulta uma tarefa pelo identificador |
| `PUT` | `/api/tarefas/{id}` | Atualiza título e descrição |
| `PATCH` | `/api/tarefas/{id}/concluir` | Marca uma tarefa como concluída pela primeira vez |
| `DELETE` | `/api/tarefas/{id}` | Remove uma tarefa |

Exemplo de JSON para `POST /api/tarefas` e `PUT /api/tarefas/{id}`:

```json
{
  "title": "Estudar arquitetura",
  "description": "Preparar diagrama e explicar o fluxo"
}
```

### Notification Service — porta 8082

| Método | Rota | Descrição |
|---|---|---|
| `POST` | `/api/notificacoes` | Registra uma notificação |
| `GET` | `/api/notificacoes` | Lista notificações, da mais recente para a mais antiga |
| `GET` | `/api/notificacoes/{id}` | Consulta uma notificação pelo identificador |

Exemplo de JSON para `POST /api/notificacoes`:

```json
{
  "taskId": 1,
  "message": "Tarefa criada: Estudar arquitetura"
}
```

## Decisões arquiteturais

### Por que usar dois serviços

Os domínios de tarefas e notificações possuem responsabilidades diferentes. Separar os serviços permite que as APIs, os bancos e os processos sejam desenvolvidos e iniciados de forma independente.

### Por que usar bancos independentes

Cada serviço possui seus próprios dados e não depende de SQL ou JPA de outro processo. Essa independência ilustra o isolamento de dados em arquiteturas de microserviços.

### Por que usar HTTP/REST

HTTP e JSON são formatos simples de inspecionar, testar e integrar. O projeto usa APIs REST com o mesmo protocolo para a interface e para a comunicação entre os dois serviços.

### Por que separar em camadas

Controller, Service, Repository e Model tornam o fluxo da aplicação mais fácil de explicar e alterar. O Controller não contém regras de persistência, e o Repository não decide o significado do domínio.

### Por que aplicar o SRP

O SRP mantém cada classe focada em uma responsabilidade clara: tratar HTTP, aplicar regras da tarefa ou notificação, acessar dados ou adaptar o transporte externo.

### Por que usar o Adapter

O Adapter permite que `TaskService` dependa da abstração `NotificationGateway`. Os detalhes da URL, do Java HTTP Client e da serialização JSON ficam concentrados em `HttpNotificationAdapter`.

### Por que tratar falhas de comunicação

A notificação é um efeito secundário da criação ou conclusão de uma tarefa. Se o Notification Service estiver fora do ar, a operação principal já terá sido salva no banco de tarefas e continuará disponível para o usuário. O Adapter registra no log respostas não sucessivas, timeout, interrupções e erros de E/S sem desfazer essa persistência.

## Dificuldades reais encontradas

- **Comunicação síncrona**: o Task Service espera a resposta de um `POST` ao Notification Service antes de concluir o envio da operação, dentro dos timeouts definidos no Adapter.
- **Disponibilidade entre serviços**: uma falha no Notification Service não impede o cadastro ou a conclusão da tarefa, mas a interface precisa mostrar esse estado separadamente.
- **Configuração de URLs**: `NOTIFICATION_SERVICE_URL` deve incluir o caminho completo `/api/notificacoes`, enquanto `TASK_SERVICE_ORIGIN` representa a origem do navegador sem o caminho da API.
- **CORS**: como a interface consulta o Notification Service diretamente, é necessário configurar `TASK_SERVICE_ORIGIN` com a origem permitida.
- **Persistência local**: o H2 em arquivo depende do diretório de trabalho e não é adequado para várias instâncias concorrentes da aplicação em um ambiente distribuído.
- **Gerenciamento de portas**: as duas aplicações precisam usar portas diferentes na execução local.

## Melhorias futuras possíveis

Estas melhorias ainda não fazem parte da implementação atual:

- Adicionar filas ou um mecanismo assíncrono para não depender de uma resposta imediata.
- Criar uma tabela ou mecanismo de outbox no Task Service para tentar reenviar notificações pendentes.
- Implementar repetição com limite e registro mais detalhado das falhas.
- Adicionar autenticação e autorização às APIs.
- Permitir cancelamento de uma tarefa concluída ou revisar o estado conforme necessidade do domínio.
- Migrar o H2 para um banco produzido para ambiente compartilhado, mantendo um banco por serviço.
- Registrar os serviços em um discovery ou gateway quando o sistema crescer.
- Fornecer uma página ou health check separado para verificar a disponibilidade dos serviços.
- Adicionar uma suíte automatizada de testes ponta a ponta com os dois processos iniciados.

# Sistema de Gerenciamento de Tarefas e Notificações

Aplicação acadêmica em dois microserviços independentes. O Task Service gerencia tarefas; o Notification Service registra e consulta os avisos recebidos. A interface web é servida como conteúdo estático pelo próprio Task Service.

## Tecnologias

Java 21, Spring Boot 3.3, Maven, Spring Web, Spring Data JPA, H2, HTML, CSS e Bootstrap.

## Arquitetura

Cada serviço tem seu próprio projeto Maven, API REST e banco H2 em arquivo: `task-service/data/task-db` e `notification-service/data/notification-db`. Nenhum serviço acessa o banco do outro.

O Task Service segue as camadas Controller (HTTP), Service (regras e orquestração), Repository (persistência) e Model (entidade). O Notification Service mantém a mesma separação. Os DTOs de entrada validam os dados recebidos pela API.

## Comunicação, Adapter e resiliência

Ao cadastrar uma tarefa ou concluí-la pela primeira vez, o Task Service salva a alteração e envia `POST /api/notificacoes` ao Notification Service, com o identificador da tarefa e a mensagem. O Notification Service valida e persiste o aviso em seu próprio banco; sua API responde com HTTP 201.

O Task Service depende da abstração `NotificationGateway`. `HttpNotificationAdapter` adapta essa abstração para HTTP usando o cliente HTTP do Java, com timeout de conexão e requisição de dois segundos. Erros de rede, interrupções e respostas HTTP não exitosas são registrados no log e não desfazem a tarefa já persistida.

O SRP é aplicado separando HTTP, regras de negócio, acesso a dados e integração externa em classes distintas. O Adapter é demonstrado por `NotificationGateway` e sua implementação HTTP.

## Interface e APIs

Acesse `http://localhost:8081` para cadastrar, listar, editar, excluir e concluir tarefas. A página obtém a URL configurada do Notification Service em `/api/config` e consulta `GET /api/notificacoes` diretamente.

- Task Service (8081): `GET/POST /api/tarefas`, `GET/PUT/DELETE /api/tarefas/{id}` e `PATCH /api/tarefas/{id}/concluir`.
- Notification Service (8082): `POST/GET /api/notificacoes` e `GET /api/notificacoes/{id}`.

## Execução

É necessário ter JDK 21 e Maven instalados. Em terminais separados, execute:

```shell
cd notification-service
mvn spring-boot:run
```

```shell
cd task-service
mvn spring-boot:run
```

Para criar e executar os JARs independentes:

```shell
mvn package
java -jar target/notification-service-1.0.0.jar
```

```shell
mvn package
java -jar target/task-service-1.0.0.jar
```

As portas e URLs dos bancos podem ser configuradas pelas variáveis `SERVER_PORT`, `TASK_DATABASE_URL`, `NOTIFICATION_DATABASE_URL` e `NOTIFICATION_SERVICE_URL`. O Task Service usa `NOTIFICATION_SERVICE_URL` tanto para o Adapter HTTP quanto para informar a interface; configure-o com a URL pública completa do Notification Service, incluindo `/api/notificacoes`. No Notification Service, `TASK_SERVICE_ORIGIN` define a origem permitida pelo CORS (esquema e domínio, sem caminho). Em dois serviços Render, configure essas variáveis com os respectivos domínios HTTPS públicos; os valores padrão correspondem à execução local nas portas 8081 e 8082.

## Testes

Execute os testes de cada projeto:

```shell
cd notification-service
mvn test
```

```shell
cd task-service
mvn test
```

Os testes verificam o registro e a consulta de notificações, o CRUD de tarefas, a persistência de tarefas com o serviço de notificações indisponível e o envio HTTP real pelo Adapter.

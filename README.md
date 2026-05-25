# Serviço Auditor de DLQ

Serviço Spring Boot responsável por consumir mensagens da Dead Letter Queue (DLQ) do AWS SQS e persistir os detalhes no banco de dados para auditoria e análise posterior.

---

## Como executar

### Pré-requisitos
- Java 17+
- Maven 3.8+
- Credenciais AWS configuradas

### Configuração

Edite o arquivo `src/main/resources/application.properties` e preencha suas credenciais:

```properties
spring.cloud.aws.credentials.access-key=SUA_ACCESS_KEY
spring.cloud.aws.credentials.secret-key=SUA_SECRET_KEY
aws.sqs.dlq-name=T0XN_SeuNome_DLQ
aws.sqs.original-queue-name=T0XN_SeuNome
```

### Rodar o projeto

```bash
./mvnw spring-boot:run
```

### Visualizar registros no banco

Acesse o console H2 em: [http://localhost:8080/h2-console](http://localhost:8080/h2-console)

- **JDBC URL:** `jdbc:h2:mem:dlq_audit`
- **User:** `sa`
- **Password:** *(deixar em branco)*

---

## Regra de Triagem de Severidade

Antes de salvar o registro, o serviço calcula a **severidade** com base na quantidade total de itens do pedido:

| Condição                       | Severidade |
|-------------------------------|------------|
| Total de itens **> 100**       | `HIGH`     |
| Total de itens **entre 50-100** | `MEDIUM`   |
| Total de itens **< 50**        | `LOW`      |

---

## Estrutura do Registro de Auditoria

```json
{
  "errorId": "uuid-gerado-pelo-servico",
  "queueName": "T0XN_ArthurStempniak",
  "payload": "{ ... conteudo bruto da mensagem ... }",
  "timestamp": "2026-05-25T14:30:00Z",
  "status": "PENDING_ANALYSIS",
  "severity": "HIGH"
}
```

---

## Justificativa da Arquitetura Escolhida

### Arquitetura escolhida: Layered Architecture (Arquitetura em Camadas)

#### O que é?

A **Arquitetura em Camadas** organiza o código em camadas horizontais com responsabilidades bem definidas, onde cada camada só pode se comunicar com a camada imediatamente abaixo dela.

#### Estrutura de pastas e o motivo de cada camada

```
src/main/java/com/example/servico_auditor_dlq/
│
├── listener/          ← Camada de Entrada (Entry Point)
│   └── DlqListener.java
│
├── service/           ← Camada de Negócio (Business Logic)
│   └── DlqAuditService.java
│
├── domain/            ← Camada de Domínio (Modelos e Contratos)
│   ├── entity/
│   │   └── DlqAuditRecord.java
│   ├── dto/
│   │   ├── OrderEventDto.java
│   │   └── OrderItemDto.java
│   └── enums/
│       ├── Severity.java
│       └── AuditStatus.java
│
└── repository/        ← Camada de Dados (Data Access)
    └── DlqAuditRepository.java
```

---

#### Por que Layered Architecture e não Hexagonal ou MVC?

**Por que NÃO MVC (Model-View-Controller)?**

O padrão MVC foi concebido para aplicações com interface gráfica a camada "View" (visão) é o pilar central que justifica sua existência. Este serviço não tem nenhuma interface de usuário, nenhum endpoint REST que retorne HTML ou JSON para um cliente.

**Por que NÃO Hexagonal (Ports & Adapters)?**

A arquitetura hexagonal brilha quando o domínio de negócio é *complexo e rico*, quando há múltiplos adaptadores de entrada e saída (ex: REST + gRPC + mensageria + múltiplos bancos de dados), e quando os casos de uso precisam ser testáveis de forma completamente isolada da infraestrutura. Ela introduz conceitos como Ports, Adapters, Application Services, Domain Services, e Repositories abstratos toda uma estrutura de isolamento que tem custo real de manutenção.

Este serviço tem uma responsabilidade única e bem delimitada: **ler da DLQ, calcular severidade, salvar no banco**. Aplicar Hexagonal aqui seria *over-engineering* criar interfaces para o repositório, portas de entrada, portas de saída, use cases isolados para uma lógica de três passos. O esforço de manutenção não é justificado pela complexidade do domínio.

**Por que SIM para Layered Architecture?**

A arquitetura em camadas é a escolha *pragmática e honesta* para este contexto:

1. **Simplicidade proporcional à complexidade do serviço:** O serviço tem uma função clara e limitada. A Layered Architecture espelha isso com uma estrutura simples: entrada → lógica → dados.

2. **Separação de responsabilidades sem burocracia:** Cada camada tem um contrato claro sem a necessidade de interfaces abstratas em todo lugar. O `DlqListener` não sabe como o dado é salvo; o `DlqAuditService` não sabe de onde veio a mensagem; o `DlqAuditRepository` não sabe nada de regra de negócio.

3. **Testabilidade adequada:** É trivial testar o `DlqAuditService` de forma unitária injetando um mock do repositório. A lógica de triagem (`calcularSeveridade`) pode ser testada de forma completamente isolada. Isso é suficiente para a complexidade do domínio.

4. **Convenção do ecossistema Spring:** O Spring Boot foi construído com este padrão em mente. Anotações como `@Service`, `@Repository`, `@Component` mapeiam diretamente para as camadas desta arquitetura. Trabalhar contra o framework geraria fricção desnecessária.

5. **Facilidade de onboarding:** Um desenvolvedor novo no projeto consegue entender o fluxo completo em menos de 5 minutos: `Listener recebe → Service processa → Repository salva`. Não há conceitos abstratos que exijam onboarding adicional.

---

#### O papel de cada camada em detalhe

**`listener/`  Camada de Entrada**

É a fronteira do sistema com o mundo externo (AWS SQS). Responsabilidade única: receber a mensagem bruta, fazer o parse do JSON e delegar para a camada de serviço. Ela não contém *nenhuma* regra de negócio. Se amanhã o canal mudar de SQS para Kafka, só esta camada precisa mudar.

O `@SqsListener` usa o modo `ON_SUCCESS` por padrão: a mensagem só é deletada da DLQ se o método retornar sem exceção. Se o banco estiver indisponível e o save lançar uma exceção, a mensagem *permanece na DLQ*  garantindo a consistência exigida pelo requisito.

**`service/`  Camada de Negócio**

Coração do sistema. É aqui que vive a **triagem de severidade**  a única regra de negócio real do serviço. Ela é completamente agnóstica à infraestrutura: não sabe que existe SQS, não sabe que existe H2, apenas aplica a lógica e chama o repositório. A anotação `@Transactional` garante que o save é atômico.

**`domain/`  Modelos e Contratos**

Contém as classes que representam os conceitos do domínio: a entidade que será persistida (`DlqAuditRecord`), os DTOs que representam a mensagem que chega da fila (`OrderEventDto`, `OrderItemDto`), e os enums de negócio (`Severity`, `AuditStatus`). Esta camada não tem dependências de frameworks externos  é Java puro (exceto as anotações JPA na entity).

**`repository/`  Camada de Dados**

Abstração do acesso ao banco de dados. Ao estender `JpaRepository`, obtemos todas as operações CRUD automaticamente. Se futuramente o banco mudar de H2 para PostgreSQL, só o `application.properties` muda  o código não é afetado.

---

#### Fluxo completo de uma mensagem

```
AWS SQS DLQ
     │
     ▼
DlqListener.consumir(payload)
     │  parse JSON → OrderEventDto
     ▼
DlqAuditService.registrar(payload, queueName, evento)
     │  calcularSeveridade(itens) → Severity
     │  monta DlqAuditRecord com UUID, timestamp, status, severity
     ▼
DlqAuditRepository.save(registro)
     │
     ▼
Banco H2 (tabela dlq_audit_record)
     │
     ▼
[Mensagem deletada da DLQ automaticamente pelo Spring Cloud AWS]
```

---

#### Conclusão

A escolha da Layered Architecture para este serviço não é uma escolha por comodismo ou desconhecimento de padrões mais sofisticados. É uma escolha **deliberada e fundamentada** no princípio de que a arquitetura deve ser proporcional à complexidade do problema. Um serviço com responsabilidade única, domínio simples e uma única fonte de entrada e saída não se beneficia da complexidade adicional de Hexagonal ou Clean Architecture  pelo contrário, seria prejudicado por ela. A Layered Architecture entrega aqui exatamente o que é necessário: organização, separação de responsabilidades, testabilidade e facilidade de manutenção.

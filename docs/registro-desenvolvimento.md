# Registro de Desenvolvimento e Validação
## Plataforma de Streaming — Módulo 55 EBAC

Versão de fechamento: 11/12/2026.

Este documento reúne as decisões, os ciclos de TDD e as evidências de
validação informadas durante o desenvolvimento. Somente etapas efetivamente
conferidas são marcadas como validadas. O empacotamento, a publicação pública
e o recebimento da entrega pela EBAC foram confirmados pelo aluno.

## 1. Objetivo

Construir uma API para gerenciar contas, usuários, planos, acesso a filmes
e histórico individual de visualizações.

O desenvolvimento utilizou TDD: escrever o teste, confirmar a falha esperada,
implementar o comportamento e refatorar com os testes aprovados.

## 2. Tecnologias e ambiente

- Java 25.
- Spring Boot 4.2.0.
- Maven e Maven Wrapper.
- Spring Web MVC.
- Spring Data JPA e Hibernate.
- PostgreSQL.
- Jakarta Validation.
- Spring Security, sessão HTTP e BCrypt.
- JUnit e Mockito.
- MockMvc para testes HTTP.
- Postman para validações manuais.

A aplicação e os testes de integração utilizam bancos PostgreSQL separados.
O projeto não utiliza H2.

### Bancos de dados

| Finalidade | Banco | Proprietário |
|---|---|---|
| Aplicação | ebac_streaming_modulo55 | ebac_streaming55_app |
| Testes de integração | ebac_streaming_modulo55_test | ebac_streaming55_test |

Configuração local: PostgreSQL em localhost:5432; aplicação na porta 8095.

| Variável de ambiente | Finalidade |
|---|---|
| STREAMING55_DB_PASSWORD | Senha do proprietário do banco da aplicação |
| STREAMING55_TEST_DB_PASSWORD | Senha do proprietário do banco de testes |

As senhas não são registradas neste documento nem inseridas no código-fonte.

A execução normal utiliza ddl-auto=update. O perfil test utiliza
ddl-auto=create-drop no banco exclusivo de testes. A autenticação utiliza
sessão HTTP e senhas armazenadas como hash BCrypt.

## 3. Modelo de domínio implementado

| Elemento | Responsabilidade |
|---|---|
| Conta | Armazenar o plano compartilhado pelos usuários |
| Usuario | Representar assinante ou vinculado, com perfil e credenciais |
| Filme | Armazenar título, gêneros, classificação, plano mínimo e duração |
| HistoricoVisualizacao | Registrar cada visualização concluída |
| Plano | Enum: BASIC, STANDARD e PREMIUM |
| TipoUsuario | Enum: ASSINANTE e NAO_ASSINANTE |
| Perfil | Enum: INFANTIL, ADOLESCENTE e ADULTO |

Regras de relacionamento:

- Cada usuário pertence a uma conta.
- Cada conta deve possuir exatamente um assinante; o cadastro cria conta e
  assinante na mesma transação.
- Cada registro de histórico pertence a um usuário e referencia um filme.
- Visualizações repetidas do mesmo filme geram registros distintos.

Tabelas conferidas: contas, usuarios, filmes, filme_generos e
historico_visualizacoes. Foram conferidas quatro chaves estrangeiras.

## 4. Regras implementadas e validadas

### Contas e usuários

- O assinante cria a conta e escolhe o plano.
- O assinante deve ter pelo menos 18 anos.
- O não assinante deve estar vinculado a uma conta existente.
- O perfil é calculado pela idade informada no cadastro.
- O e-mail é normalizado para letras minúsculas e deve ser único.
- Apenas o assinante administra a própria conta e seus vinculados.
- Usuários não podem administrar contas de terceiros.
- Remover um vinculado exclui seu histórico, preservando a conta e os filmes.
- Encerrar a conta exclui o assinante, os vinculados e seus históricos,
  preservando os filmes e os dados de outras contas.

### Planos

| Plano | Máximo de vinculados adicionais | Filmes permitidos |
|---|---:|---|
| BASIC | 0 | BASIC |
| STANDARD | 2 | BASIC e STANDARD |
| PREMIUM | 4 | BASIC, STANDARD e PREMIUM |

A cota não inclui o assinante. O plano pertence à conta e é compartilhado
pelos seus usuários. O bloqueio pessimista da conta coordena as operações
de gerenciamento e impede ultrapassar a cota em inclusões concorrentes.

### Perfis e classificação etária

Convenção adotada para resolver as lacunas dos slides:

| Idade | Perfil | Classificações permitidas |
|---|---|---|
| Menor de 12 anos | INFANTIL | 0 e 12 |
| De 12 a 17 anos | ADOLESCENTE | 0, 12 e 16; 18 mediante autorização do assinante |
| A partir de 18 anos | ADULTO | 0, 12, 16 e 18 |

O acesso sempre respeita também o plano da conta. A autorização especial
não amplia as permissões do perfil infantil. Essas são regras da simulação
didática; não representam uma interpretação de normas de classificação.

### Autenticação e proteção das operações

- Login com e-mail e senha, utilizando BCrypt para conferir o hash.
- Autenticação mantida em sessão HTTP, com troca do identificador no login.
- Token CSRF renovado após o login.
- CSRF exigido nas operações de alteração, inclusive cadastro público e login.
- Identidade do solicitante obtida da sessão, sem aceitar um ID escolhido
  pelo cliente para atuar em nome de outra pessoa.
- Existência do usuário conferida no banco nas operações autenticadas.
- Sessões de usuários excluídos impedidas de executar operações protegidas.
- Respostas públicas sem senha ou hash.
- Logout e encerramento da conta invalidam a sessão atual.

### Catálogo e visualização

- Listar somente filmes permitidos pelo plano e pelo perfil.
- Para PREMIUM, apresentar somente o título de cada filme.
- Para BASIC e STANDARD, apresentar título e plano mínimo.
- Validar o acesso antes de iniciar a simulação e novamente antes do registro.
- Bloquear conteúdo não permitido com mensagem explicativa.
- Simular a duração cadastrada, entre 0 e 10 segundos.
- Realizar a espera fora da transação com o banco.
- Registrar somente a visualização concluída e ainda autorizada.
- Não registrar tentativas bloqueadas ou simulações interrompidas.

A aplicação simula uma visualização; não realiza transmissão de vídeo.

### Migração de plano

- Somente o assinante pode alterar o plano da própria conta.
- Upgrade preserva os vinculados e seus históricos.
- Qualquer downgrade exclui todos os vinculados e seus históricos,
  conforme a determinação específica dos slides.
- Após downgrade para STANDARD, podem ser criados até dois novos vinculados.
- Migrar para o plano atual não provoca exclusões.

### Histórico

- Cada visualização concluída gera um registro independente.
- Repetições do mesmo filme são preservadas.
- A ordenação é crescente por assistidoEm e, em caso de empate, por ID.
- Cada usuário consulta somente o próprio histórico.
- A consulta é paginada: page começa em zero; size aceita de 1 a 100.
- Os valores padrão são página 0 e tamanho 20.

## 5. Organização final do código

Pacote raiz: br.com.ebac.streaming.

| Pacote | Responsabilidade |
|---|---|
| config | Configuração de segurança e BCrypt |
| autenticacao | Login, CSRF e identificação do usuário da sessão |
| conta | Conta, repositório, migração e gerenciamento |
| usuario | Usuários, repositório, cadastro e DTOs |
| filme | Filmes, repositório, catálogo e visualização |
| historico | Persistência, consulta e DTOs do histórico |
| dominio | Enums e política de acesso compartilhados |
| exception | Tratamento global de erros |

A classe EbacStreamingModulo55Application permanece no pacote raiz.
Os testes foram organizados nos pacotes correspondentes às funcionalidades.
A refatoração foi validada com as mesmas 142 execuções de testes aprovadas.

## 6. Fluxogramas

### Fluxo de desenvolvimento

```mermaid
flowchart TD
    A["Requisitos e modelagem"] --> B["Projeto, documentação e bancos"]
    B --> C["Escrever teste da próxima regra"]
    C --> D["Confirmar falha esperada"]
    D --> E["Implementar a regra"]
    E --> F["Executar testes e refatorar"]
    F --> G{"Grupo de regras concluído?"}
    G -->|Não| C
    G -->|Sim| H["Validar APIs e atualizar o registro"]
    H --> I{"Todo o escopo concluído?"}
    I -->|Não| C
    I -->|Sim| J["Revisar, empacotar e publicar"]
    J --> K["Entregar o link à EBAC"]
```

### Fluxo de visualização

```mermaid
flowchart TD
    A["Requisição para assistir"] --> B{"Usuário e filme válidos?"}
    B -->|Não| C["Retornar erro sem registrar"]
    B -->|Sim| D{"Plano e perfil permitem?"}
    D -->|Não| C
    D -->|Sim| E["Simular duração fora da transação"]
    E --> F{"Espera concluída?"}
    F -->|Não| C
    F -->|Sim| G{"Revalidação permite registrar?"}
    G -->|Não| C
    G -->|Sim| H["Salvar nova visualização"]
    H --> I["Retornar sucesso"]
```

## 7. Etapas e evidências

| Identificador | Etapa | Situação | Evidência |
|---|---|---|---|
| 55.01 | Criar projeto e sincronizar Maven | Validada | Confirmação da criação e sincronização |
| 55.02 | Criar registro e fluxograma inicial | Validada | Documento, fluxo e limites etários conferidos |
| 55.03 | Preparar PostgreSQL da aplicação e dos testes | Validada | Bancos e proprietários separados conferidos |
| 55.04 | Configurar e validar a inicialização | Validada | Aplicação na porta 8095 e teste inicial conectado ao PostgreSQL de testes |
| 55.05 | TDD de perfil etário e plano | Validada | Ciclos RED/GREEN; 20 testes conjuntos aprovados |
| 55.06 | Acesso por classificação etária | Validada | 19 testes de acesso; 39 testes conjuntos aprovados |
| 55.07 | Política conjunta de plano e perfil | Validada | 10 testes da política; 49 testes conjuntos aprovados |
| 55.08 | Mapear entidades persistentes | Validada | Cinco tabelas, quatro chaves estrangeiras e 50 testes aprovados |
| 55.09 | Criar os quatro repositórios | Validada | Repositórios inicializados e 50 testes aprovados |
| 55.10 | Preparar DTOs de cadastro e BCrypt | Validada | Compilação sem erros |
| 55.11 | Cadastro de assinantes com TDD | Validada | 11 cenários de cadastro; 60 testes unitários conjuntos aprovados |
| 55.12 | Integração do cadastro de assinantes | Validada | Três testes com PostgreSQL, BCrypt real e rollback aprovados |
| 55.13 | Cadastro de vinculados com TDD | Validada | Nove cenários; 69 testes unitários conjuntos aprovados |
| 55.14 | Integração e concorrência dos vinculados | Validada | Três testes de integração e um concorrente aprovados, sem ultrapassar a cota |
| 55.15 | Remoção de vinculados com TDD | Validada | Seis cenários; 75 testes unitários conjuntos aprovados |
| 55.16 | Integração da remoção de vinculados | Validada | Três testes de remoção, preservação dos demais dados e reutilização da vaga aprovados |
| 55.17 | Migração de plano e encerramento | Validada | 13 testes unitários, 10 de integração e suíte com 109 testes aprovados |
| 55.18 | APIs de gerenciamento, sessão e CSRF | Validada | Oito testes HTTP adicionados; suíte com 117 testes aprovados |
| 55.19 | Catálogo por plano e perfil | Validada | 12 testes HTTP adicionados; suíte com 129 testes aprovados |
| 55.20 | Visualização e histórico | Validada | 13 testes HTTP adicionados; suíte com 142 testes aprovados |
| 55.21 | Refatoração dos pacotes e imports | Validada | Mesmas 142 execuções de testes aprovadas após a reorganização |
| 55.22A | Postman: cadastro, login e cota | Validada | CSRF, cadastro, duplicidade, credenciais e cota Standard conferidos |
| 55.22B | Postman: catálogo e histórico | Validada | Filtros, bloqueios, duração, repetições, paginação, isolamento e restrições de gerenciamento conferidos |
| 55.22C | Postman: gerenciamento e encerramento | Validada | Migração, preservação no upgrade, remoção, downgrade, novo cadastro, logout e encerramento conferidos |
| 55.23 | Consolidar documentação final | Validada | README, carga SQL e registro com matriz de requisitos e fluxogramas confirmados |
| 55.24 | Gerar e executar o JAR | Validada | 142 testes aprovados; pacote gerado; JAR conectado ao PostgreSQL da aplicação e API respondendo 200 |
| 55.25 | Revisar arquivos para versionamento | Validada | Arquivos preparados para o commit, com configurações por variáveis de ambiente |
| 55.26 | Realizar o primeiro commit | Validada | Commit 2fa54fd e diretório de trabalho limpo confirmados |
| 55.27 | Publicar repositório público | Validada | Repositório acessível em janela anônima, com código e README |
| 55.28 | Enviar o link à EBAC | Validada | Link enviado e recebimento confirmado pela plataforma |

### Ajustes registrados durante o desenvolvimento

- Algumas classes foram inicialmente criadas fora do diretório de código-fonte.
  Após reposicioná-las em src/main/java/br/com/ebac/streaming e reiniciar a
  aplicação, as cinco tabelas foram confirmadas no PostgreSQL.
- O teste HTTP de login foi ajustado para simular a apresentação de um
  identificador de sessão válido no MockMvc, mantendo a verificação da troca
  desse identificador após a autenticação.
- A reorganização em subpacotes exigiu a correção manual dos imports.
  A suíte completa permaneceu aprovada após a correção.

## 8. Registro dos ciclos de TDD

### Ciclo 1 — Classificação do perfil etário

- Teste: PerfilTest, com seis cenários de classificação e um de idade inválida.
- RED: sete execuções, com uma falha e seis erros decorrentes da implementação temporária.
- GREEN: sete testes aprovados após implementar a regra.
- Resultado: classificação por idade e rejeição de valores negativos validadas.

### Ciclo 2 — Cota e acesso por plano

- Teste: PlanoTest, com três cenários de cota, nove combinações de acesso e
  um cenário de plano mínimo ausente.
- RED: 13 execuções reprovadas com métodos temporários.
- GREEN: 13 testes de plano aprovados; 20 testes conjuntos aprovados.
- Revisão: níveis explícitos de acesso, sem depender da ordem das constantes do enum.

### Ciclo 3 — Acesso por classificação etária

- Teste: PerfilAcessoTest, com 15 cenários de acesso e quatro classificações inválidas.
- RED: 19 execuções reprovadas com método temporário.
- GREEN: 19 testes de acesso aprovados; 39 testes conjuntos aprovados.
- Resultado: classificações 0, 12, 16 e 18, autorização para adolescentes e
  manutenção das restrições infantis validadas.

### Ciclo 4 — Política conjunta de acesso

- Teste: PoliticaAcessoTest, com oito combinações e dois casos de dados obrigatórios ausentes.
- RED: 10 execuções reprovadas com método temporário.
- GREEN: 10 testes da política aprovados; 49 testes conjuntos aprovados.
- Revisão: reutilização das regras de Plano e Perfil na política compartilhada
  pelo catálogo e pela visualização.

### Ciclo 5 — Cadastro de assinantes

- Teste: CadastroAssinanteTest, com 11 cenários.
- RED: 11 execuções reprovadas com método temporário.
- GREEN: 11 testes de cadastro aprovados; 60 testes unitários conjuntos aprovados.
- Comportamentos: criação da conta e do assinante, normalização do e-mail,
  armazenamento do hash e rejeição de duplicidade, idade inválida, dados
  obrigatórios ausentes e senha acima de 72 bytes.
- Revisão: conta e usuário cadastrados na mesma transação.
- Complementação concluída no 55.12: PostgreSQL, BCrypt real e rollback.

### Ciclo 6 — Cadastro de vinculados

- Teste: CadastroVinculadoTest, com nove cenários.
- RED: nove execuções reprovadas com método temporário.
- GREEN: nove testes aprovados; 69 testes unitários conjuntos aprovados.
- Comportamentos: permissão do assinante, vínculo com a própria conta,
  cálculo do perfil, hash, unicidade do e-mail e cota do plano.
- Revisão: bloqueio da conta dentro da transação antes de conferir a cota.
- Complementação concluída no 55.14: persistência, permissões e concorrência.

### Ciclo 7 — Remoção de vinculados

- Teste: RemocaoVinculadoTest, com seis cenários.
- RED: seis execuções reprovadas com método temporário.
- GREEN: seis testes aprovados; 75 testes unitários conjuntos aprovados.
- Comportamentos: somente o assinante remove vinculados da própria conta;
  a operação não remove o assinante; histórico excluído antes do usuário.
- Revisão: bloqueio e exclusões na mesma transação, preservando conta e filmes.
- Complementação concluída no 55.16: remoção, preservação dos demais dados
  e reutilização da vaga no PostgreSQL.

### Ciclo 8 — Migração e encerramento

- Teste unitário: MigracaoEncerramentoTest, com 13 cenários.
- RED: 13 execuções reprovadas com métodos temporários.
- GREEN: 13 testes aprovados; 88 testes unitários conjuntos aprovados.
- Migração: upgrade preserva vinculados e históricos; downgrade exclui todos
  os vinculados e seus históricos; mesmo plano não provoca exclusões.
- Encerramento: exclui históricos, usuários e conta, preservando filmes e
  dados de outras contas.
- Revisão: identificação do assinante e bloqueio compartilhados pelas operações.
- Integração: 10 testes aprovados; suíte completa com 109 testes aprovados.

### Ciclo 9 — APIs e autenticação

- Teste: AutenticacaoContaApiTest, com oito execuções.
- RED: oito testes HTTP reprovados pelos recursos ainda ausentes.
- GREEN: APIs de cadastro e gerenciamento, autenticação por sessão e CSRF implementados.
- Conferidos: respostas sem senha ou hash, identidade obtida da sessão,
  troca do identificador, operações restritas ao assinante e rejeição de
  sessões de usuários excluídos.
- Ajuste: simulação de identificador de sessão válido no MockMvc.
- Resultado: suíte completa com 117 testes aprovados.

### Ciclo 10 — Catálogo de filmes

- Teste: CatalogoFilmesApiTest, com 12 execuções.
- RED: 11 falhas e nenhum erro; consultas autenticadas retornaram 404 pela
  ausência do endpoint. A verificação de autenticação já passou.
- GREEN: filtros por plano e perfil, autorização de adolescentes, formato
  específico para Premium, catálogo vazio e rejeição de usuário excluído.
- Resultado: suíte completa com 129 testes aprovados.

### Ciclo 11 — Visualização e histórico

- Teste: AssistirHistoricoApiTest, com 13 execuções.
- RED: 11 falhas e nenhum erro pelos recursos ainda ausentes; duas execuções
  passaram com as proteções de segurança existentes.
- GREEN: validação de acesso, duração simulada, registro de conclusão,
  repetições, ordenação, paginação e isolamento do histórico.
- Resultado: suíte completa com 142 testes aprovados.
- Refatoração posterior: subpacotes e imports reorganizados no 55.21,
  mantendo as 142 execuções aprovadas.

## 9. Integração com PostgreSQL e validação automatizada

### Cadastro de assinantes — 55.12

- Teste: CadastroAssinanteIntegrationTest.
- Três testes aprovados: persistência da conta e do assinante com BCrypt real,
  rejeição de duplicidade e rollback após falha na persistência do usuário.
- Serviços e repositórios reais, sem transação na classe de teste para não
  mascarar o comportamento transacional do serviço.

### Cadastro de vinculados — 55.14A

- Teste: CadastroVinculadoIntegrationTest.
- Três testes aprovados: persistência com vínculo e hash, bloqueio ao atingir
  a cota e proibição de cadastro solicitado por um vinculado.

### Concorrência de vinculados — 55.14B

- Teste: ConcorrenciaCadastroVinculadoTest.
- Um teste aprovado: duas tarefas liberadas conjuntamente disputaram a
  última vaga da conta Standard.
- Um cadastro foi confirmado e o outro rejeitado com status 409.
- Quantidade final: dois vinculados e um assinante, sem exceder a cota.

### Remoção de vinculados — 55.16

- Teste: RemocaoVinculadoIntegrationTest.
- Três testes aprovados: exclusão do usuário e histórico com preservação dos
  demais dados; reutilização da vaga; bloqueio de remoção em outra conta.
- Histórico preparado pelos repositórios e execução sem transação na classe de teste.

### Migração e encerramento — 55.17

- Teste: MigracaoEncerramentoIntegrationTest.
- Dez testes aprovados: nove combinações de migração e um encerramento.
- Conferida a criação de dois novos vinculados após downgrade de PREMIUM
  para STANDARD, com rejeição da terceira inclusão.

### Composição da suíte validada

| Grupo | Execuções |
|---|---:|
| Testes unitários de regras e serviços | 88 |
| Integração dos serviços com PostgreSQL, incluindo concorrência | 20 |
| Teste de inicialização do contexto | 1 |
| APIs de gerenciamento e autenticação | 8 |
| API de catálogo | 12 |
| APIs de visualização e histórico | 13 |
| Total | 142 |

Último resultado confirmado após a reorganização dos pacotes:

```text
Tests run: 142, Failures: 0, Errors: 0, Skipped: 0
```

As quantidades representam execuções, incluindo os cenários parametrizados,
e não a quantidade de classes ou de métodos de teste.

## 10. Validação manual no Postman

A validação manual utilizou o banco da aplicação e a coleção
EBAC — Streaming módulo 55.

| Bloco | Verificações | Resultado |
|---|---|---|
| 55.22A | CSRF, cadastro, e-mail duplicado, login correto e incorreto, cota Standard | Validado |
| 55.22B | Catálogo por plano e perfil, bloqueios, duração, repetições, paginação, isolamento e proibição de gerenciamento por vinculado | Validado |
| 55.22C | Upgrade, preservação dos vinculados e históricos, remoção individual, downgrade, novo cadastro, logout e encerramento | Validado |

Foram utilizados Ana Manual, Bruno Manual, Carla Manual e Diego Manual.
Ao finalizar o roteiro, a consulta aos quatro e-mails não retornou usuários.
Os seis filmes de demonstração permaneceram no banco.

Os IDs utilizados nas URLs foram os números gerados pelo PostgreSQL.
O cliente preservou o cookie da sessão e atualizou o CSRF após cada login.

## 11. Atendimento às funcionalidades obrigatórias

| Funcionalidade | Implementação principal | Evidência |
|---|---|---|
| Criação de assinantes e vinculados | CadastroUsuarioService | Testes unitários, integração e Postman |
| Restrição do gerenciamento ao assinante da conta | GerenciamentoContaService e autenticação por sessão | Testes unitários, HTTP e Postman |
| Cota de compartilhamento | Plano e bloqueio pessimista da conta | Testes unitários, integração concorrente e Postman |
| Catálogo por plano e perfil | PoliticaAcesso e CatalogoFilmesService | Testes unitários da política, HTTP e Postman |
| Migração para os usuários da conta | GerenciamentoContaService e plano compartilhado pela Conta | Testes unitários, integração e Postman |
| Visualização com bloqueio e registro | VisualizacaoService e RegistroVisualizacaoService | Testes HTTP e Postman |
| Histórico individual, ordenado e com repetições | HistoricoService e HistoricoVisualizacaoRepository | Testes HTTP e Postman |

## 12. Documentação, empacotamento e entrega

| Item | Situação |
|---|---|
| Implementação das funcionalidades | Concluída |
| Suíte automatizada de 142 execuções | Aprovada |
| Validação manual das APIs | Concluída |
| Reorganização em subpacotes | Validada |
| Documentação do projeto | Consolidada |
| Empacotamento e conferência do JAR | Concluídos |
| Revisão dos arquivos para versionamento | Concluída |
| Commit da implementação | Realizado — 2fa54fd |
| Publicação em repositório público | Confirmada |
| Envio do link à EBAC | Realizado; recebimento confirmado |

### Empacotamento

A execução de ./mvnw clean verify foi concluída com 142 testes aprovados e
BUILD SUCCESS. Foi gerado o artefato:

```text
target/ebac-streaming-modulo-55-0.0.1-SNAPSHOT.jar
```

O JAR foi executado fora do IntelliJ, conectado ao banco
ebac_streaming_modulo55, na porta 8095. A requisição GET /auth/csrf retornou
status 200. A execução foi encerrada após a conferência.

### Versionamento e publicação

- Usuário no GitHub: Joiner-BS.
- Repositório: ebac-streaming-modulo-55.
- Visibilidade: pública.
- Branch: main.
- Commit de implementação publicado na entrega: 2fa54fd.
- Mensagem: Implementa plataforma de streaming do modulo 55 com testes e documentacao.
- Diretório de trabalho limpo confirmado após o primeiro commit.

Repositório público:

[Joiner-BS/ebac-streaming-modulo-55](https://github.com/Joiner-BS/ebac-streaming-modulo-55)

O acesso foi conferido pelo aluno em janela anônima, com visualização dos
arquivos e do README. O JAR e a pasta target não integram a entrega do
código-fonte; o pacote é reproduzido pelo Maven.

### Entrega acadêmica

- Exercício: módulo 55 da EBAC.
- Link do repositório público enviado na plataforma.
- Recebimento confirmado pela EBAC em 11/12/2026, conforme informado pelo aluno.
- Situação registrada: entregue, com recebimento confirmado.

### Fechamento deste registro

Este texto consolida os marcos confirmados até o recebimento da entrega.
Sua substituição no projeto e publicação devem ser realizadas em um commit
exclusivo de documentação, posterior ao commit 2fa54fd. O identificador acima
refere-se à implementação publicada na entrega, não ao commit documental.

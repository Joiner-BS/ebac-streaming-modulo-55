# Plataforma de Streaming — Módulo 55

Projeto acadêmico desenvolvido para o exercício do módulo 55 da EBAC.

A aplicação implementa o backend de uma plataforma de streaming, com
contas, usuários assinantes e vinculados, planos de acesso, restrições
por perfil etário e histórico individual de visualizações.

## Tecnologias

- Java 25.
- Spring Boot 4.2.0.
- Maven e Maven Wrapper.
- Spring Web MVC.
- Spring Data JPA e Hibernate.
- Spring Security.
- Bean Validation.
- PostgreSQL.
- BCrypt.
- JUnit e Mockito.
- MockMvc.
- Postman para validação manual.

Os testes de integração utilizam PostgreSQL em um banco exclusivo.
O projeto não utiliza H2.

## Funcionalidades

- Cadastro de conta com usuário assinante.
- Cadastro e remoção de usuários vinculados.
- Controle da cota de compartilhamento.
- Autenticação por sessão HTTP.
- Restrição das operações de gerenciamento ao assinante da conta.
- Listagem de filmes permitidos pelo plano e pelo perfil do usuário.
- Migração de plano.
- Simulação da visualização de filmes.
- Histórico individual, paginado, com ordenação e repetições.
- Encerramento da conta e exclusão dos usuários vinculados.

## Regras de negócio

### Planos

| Plano | Vinculados adicionais | Filmes permitidos |
|---|---:|---|
| BASIC | 0 | Filmes BASIC |
| STANDARD | 2 | Filmes BASIC e STANDARD |
| PREMIUM | 4 | Filmes BASIC, STANDARD e PREMIUM |

A cota não inclui o usuário assinante.

Os vinculados utilizam o plano da conta. O acesso a um filme também
depende do perfil individual do usuário.

### Perfis

| Idade | Perfil | Classificações permitidas |
|---|---|---|
| Menor de 12 anos | INFANTIL | 0 e 12 |
| De 12 a 17 anos | ADOLESCENTE | 0, 12 e 16; classificação 18 mediante autorização |
| A partir de 18 anos | ADULTO | 0, 12, 16 e 18 |

O assinante deve ter pelo menos 18 anos.

Para resolver as lacunas dos limites etários do enunciado, foram
adotadas as seguintes convenções: 12 anos pertence ao perfil adolescente
e 18 anos pertence ao perfil adulto.

A autorização para conteúdo adulto não amplia o acesso do perfil infantil.

### Gerenciamento da conta

Somente o assinante pode:

- Adicionar e remover vinculados da própria conta.
- Migrar o plano.
- Encerrar a conta.

Um vinculado precisa pertencer a uma conta existente.

O sistema utiliza bloqueio pessimista na conta para coordenar operações
concorrentes de gerenciamento e impedir o excesso de vinculados.

### Migração

- Upgrade: mantém os vinculados e seus históricos.
- Downgrade: exclui todos os vinculados e seus históricos.
- Migração para o plano atual: mantém o estado da conta.

A exclusão de todos os vinculados no downgrade segue a regra específica
do exercício, mesmo quando a quantidade existente caberia no novo plano.

### Catálogo

A listagem considera conjuntamente o plano da conta e o perfil do usuário.

- PREMIUM: cada item contém somente `titulo`.
- BASIC e STANDARD: cada item contém `titulo` e `planoMinimo`.

### Visualização e histórico

Cada filme possui duração simulada entre 0 e 10 segundos.

O serviço valida o acesso, aguarda a duração e confere novamente as
permissões antes de registrar a conclusão. A espera ocorre fora da
transação com o banco.

Tentativas bloqueadas ou visualizações interrompidas não geram histórico.

Cada visualização concluída gera um registro independente. Portanto,
assistir ao mesmo filme duas vezes produz dois registros.

O histórico:

- Pertence ao usuário autenticado.
- É ordenado por data crescente e, em caso de empate, por ID crescente.
- Preserva repetições.
- Possui paginação.

Encerrar a conta exclui o assinante, os vinculados e seus históricos.
Os filmes permanecem cadastrados.

## Organização do código

Pacote raiz: `br.com.ebac.streaming`.

| Pacote | Responsabilidade |
|---|---|
| `config` | Configuração de segurança e BCrypt |
| `autenticacao` | Login, CSRF e identificação do usuário da sessão |
| `conta` | Conta, migração e gerenciamento |
| `usuario` | Usuários, cadastro e repositório |
| `filme` | Filmes, catálogo e visualização |
| `historico` | Persistência e consulta de visualizações |
| `dominio` | Enums e política de acesso compartilhados |
| `exception` | Tratamento global de erros |

A classe principal permanece no pacote raiz.

## Modelo de dados

Entidades principais:

- `Conta`: plano contratado.
- `Usuario`: dados de acesso, tipo, perfil e vínculo com a conta.
- `Filme`: título, classificação, gêneros, plano mínimo e duração.
- `HistoricoVisualizacao`: usuário, filme e instante da conclusão.

Tabelas:

- `contas`.
- `usuarios`.
- `filmes`.
- `filme_generos`.
- `historico_visualizacoes`.

## Preparação do PostgreSQL

Crie dois bancos com proprietários distintos:

| Uso | Banco | Proprietário |
|---|---|---|
| Aplicação | `ebac_streaming_modulo55` | `ebac_streaming55_app` |
| Testes | `ebac_streaming_modulo55_test` | `ebac_streaming55_test` |

A configuração local utiliza PostgreSQL em `localhost:5432`.

Configure uma senha para cada proprietário. As senhas são informadas
por variáveis de ambiente e não devem ser inseridas no código-fonte.

| Variável | Finalidade |
|---|---|
| `STREAMING55_DB_PASSWORD` | Senha do proprietário do banco da aplicação |
| `STREAMING55_TEST_DB_PASSWORD` | Senha do proprietário do banco de testes |

Arquivos de configuração:

- `src/main/resources/application.properties`.
- `src/test/resources/application-test.properties`.

Durante o desenvolvimento, a aplicação utiliza `ddl-auto=update`.

O perfil `test` utiliza `ddl-auto=create-drop`: cria e remove as tabelas
no banco exclusivo de testes.

## Execução da aplicação

Os comandos abaixo utilizam Git Bash, na raiz do projeto.

```bash
read -rsp "Senha do PostgreSQL da aplicação: " STREAMING55_DB_PASSWORD
export STREAMING55_DB_PASSWORD
./mvnw spring-boot:run
```

A aplicação utiliza a porta `8095`.

URL base:

```text
http://localhost:8095
```

Para encerrar, pressione `Ctrl+C`. Depois remova a variável da sessão:

```bash
unset STREAMING55_DB_PASSWORD
```

Também é possível executar pelo IntelliJ, configurando
`STREAMING55_DB_PASSWORD` na configuração de execução.

Na execução normal, mantenha o perfil `test` desativado.

## Filmes de demonstração

Após iniciar a aplicação e criar as tabelas, execute:

```text
docs/carga-inicial.sql
```

Execute esse arquivo no banco `ebac_streaming_modulo55`.

O script cadastra seis filmes e evita novas inserções quando seus
títulos já existem. Ele não atualiza filmes anteriormente cadastrados.

O cadastro manual de filmes é permitido pelo enunciado.

Os IDs são gerados pelo banco e devem ser consultados após a carga.
Nas URLs de visualização, utilize o ID numérico do filme.

## Autenticação e CSRF

A aplicação utiliza sessão HTTP com cookie `JSESSIONID`.

Sequência para autenticar:

1. Enviar `GET /auth/csrf`.
2. Guardar o campo `token` retornado.
3. Enviar `POST /auth/login` com e-mail e senha.
4. Informar o token no header `X-CSRF-TOKEN`.
5. Após o login, consultar `GET /auth/csrf` novamente.
6. Utilizar o novo token nas operações que alteram dados.

O cliente deve preservar o cookie de sessão.

O login troca o identificador da sessão e renova o token CSRF.
O logout invalida a sessão.

Os endpoints públicos de cadastro e login também exigem CSRF.
As operações de consulta por GET não exigem esse header.

As senhas são armazenadas com BCrypt. As respostas públicas não
incluem senha ou hash.

O cadastro exige senha entre 8 e 64 caracteres, respeitando também
o limite de 72 bytes em UTF-8 do BCrypt.

A identidade do solicitante vem da sessão. O cliente não escolhe
um ID de usuário para atuar em nome de outra pessoa.

## Endpoints

| Método | Endpoint | Acesso | Sucesso |
|---|---|---|---|
| GET | `/auth/csrf` | Público | 200 |
| POST | `/contas` | Público, com CSRF | 201 |
| POST | `/auth/login` | Público, com CSRF | 200 |
| POST | `/auth/logout` | Com CSRF | 204 |
| POST | `/conta/usuarios` | Assinante, com CSRF | 201 |
| DELETE | `/conta/usuarios/{id}` | Assinante da conta, com CSRF | 204 |
| PATCH | `/conta/plano` | Assinante, com CSRF | 200 |
| DELETE | `/conta` | Assinante, com CSRF | 204 |
| GET | `/filmes` | Usuário autenticado | 200 |
| POST | `/filmes/{id}/assistir` | Usuário autorizado, com CSRF | 200 |
| GET | `/historico` | Usuário autenticado | 200 |

### Cadastro do assinante

```json
{
  "nome": "Ana",
  "email": "ana@example.com",
  "idade": 30,
  "senha": "Senha55!Exemplo",
  "plano": "STANDARD"
}
```

### Login

```json
{
  "email": "ana@example.com",
  "senha": "Senha55!Exemplo"
}
```

### Cadastro de vinculado

```json
{
  "nome": "Bruno",
  "email": "bruno@example.com",
  "idade": 15,
  "senha": "Senha55!Exemplo",
  "autorizadoConteudoAdulto": false
}
```

### Migração de plano

```json
{
  "plano": "PREMIUM"
}
```

### Visualização

```http
POST /filmes/1/assistir
```

Utilize o ID real do filme. Essa operação não recebe corpo.

### Histórico

```http
GET /historico?page=0&size=20
```

- `page`: começa em zero.
- `size`: entre 1 e 100.
- Valores padrão: página 0 e tamanho 20.

A resposta contém `conteudo`, `pagina`, `tamanho`,
`totalElementos` e `totalPaginas`.

## Respostas de erro

| Status | Exemplos |
|---|---|
| 400 | Dados de entrada ou paginação inválidos |
| 401 | Credenciais inválidas, ausência de autenticação ou usuário da sessão excluído |
| 403 | CSRF inválido, operação sem permissão ou filme bloqueado |
| 404 | Filme ou recurso solicitado não encontrado |
| 409 | E-mail duplicado, cota atingida ou conflito de negócio |
| 503 | Interrupção da simulação de visualização |

As mensagens explicam o motivo da falha sem expor informações de senha
ou detalhes internos do banco.

## Testes

O desenvolvimento utilizou ciclos RED, GREEN e refatoração.

A suíte validada possui 142 execuções de testes, incluindo:

- Regras de perfil, plano e classificação etária.
- Cadastro, exceções e interações com mocks.
- BCrypt real e rollback de transações.
- Concorrência no cadastro de vinculados.
- Migrações, remoções e encerramento.
- Autenticação, sessão e CSRF.
- Catálogo e restrições de acesso.
- Duração simulada e registro de visualizações.
- Histórico individual, repetições, ordenação e paginação.

Para executar:

```bash
read -rsp "Senha do PostgreSQL de testes: " STREAMING55_TEST_DB_PASSWORD
export STREAMING55_TEST_DB_PASSWORD
./mvnw clean test
unset STREAMING55_TEST_DB_PASSWORD
```

O perfil `test` é ativado pelas classes de integração.

As APIs também foram validadas manualmente no Postman, utilizando
o banco da aplicação.

## Geração do pacote

Para executar as verificações e gerar o JAR:

```bash
read -rsp "Senha do PostgreSQL de testes: " STREAMING55_TEST_DB_PASSWORD
export STREAMING55_TEST_DB_PASSWORD
./mvnw clean verify
unset STREAMING55_TEST_DB_PASSWORD
```

Artefato esperado:

```text
target/ebac-streaming-modulo-55-0.0.1-SNAPSHOT.jar
```

Para executar o JAR, configure `STREAMING55_DB_PASSWORD` e utilize:

```bash
java -jar target/ebac-streaming-modulo-55-0.0.1-SNAPSHOT.jar
```

## Registro de desenvolvimento

As etapas, decisões e pontos de controle estão documentados em:

```text
docs/registro-desenvolvimento.md
```

## Escopo acadêmico

A aplicação simula a visualização por uma espera de até dez segundos.
Não realiza transmissão de vídeo.

Não possui interface visual. As operações são disponibilizadas por API,
com exceção da carga manual de filmes permitida pelo exercício.
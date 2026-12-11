package br.com.ebac.streaming.autenticacao;

import br.com.ebac.streaming.dominio.Plano;

import br.com.ebac.streaming.conta.ContaRepository;
import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import br.com.ebac.streaming.usuario.*;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Verifica as APIs com Spring Security, sessão e PostgreSQL reais.
 * Não substitui serviços ou repositórios por mocks.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AutenticacaoContaApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CadastroUsuarioService cadastroService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private HistoricoVisualizacaoRepository historicoRepository;

    private Usuario assinante;

    @BeforeEach
    void prepararBanco() {

        limparDados();

        assinante = cadastroService.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Ana", "ana@example.com", 30,
                        "Senha55!Teste", Plano.STANDARD
                )
        );
    }

    @AfterEach
    void limparBanco() {
        limparDados();
    }

    @Test
    void deveCadastrarContaSemExporHash() throws Exception {

        Sessao sessao = csrf(null);

        mvc.perform(
                        post("/contas")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "nome": "Beatriz",
                                          "email": "beatriz@example.com",
                                          "idade": 25,
                                          "senha": "Senha55!Teste",
                                          "plano": "BASIC"
                                        }
                                        """)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Beatriz"))
                .andExpect(jsonPath("$.tipo").value("ASSINANTE"))
                .andExpect(jsonPath("$.perfil").value("ADULTO"))
                .andExpect(jsonPath("$.plano").value("BASIC"))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        assertTrue(usuarioRepository.existsByEmail(
                "beatriz@example.com"
        ));
    }

    @Test
    void deveRejeitarSenhaIncorreta() throws Exception {

        Sessao sessao = csrf(null);

        mvc.perform(
                        post("/auth/login")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "email": "ana@example.com",
                                          "senha": "SenhaErrada55!"
                                        }
                                        """)
                )
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem")
                        .value("E-mail ou senha inválidos."));
    }

    @Test
    void deveExigirLoginParaAdministrarConta() throws Exception {

        // Token CSRF válido não substitui a autenticação.
        Sessao sessao = csrf(null);

        mvc.perform(
                        post("/conta/usuarios")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dadosVinculado("bruno@example.com"))
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveExigirCsrfMesmoComLogin() throws Exception {

        Sessao sessao = login("ana@example.com");

        mvc.perform(
                        post("/conta/usuarios")
                                .session(sessao.http())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dadosVinculado("bruno@example.com"))
                )
                .andExpect(status().isForbidden());

        assertFalse(usuarioRepository.existsByEmail(
                "bruno@example.com"
        ));
    }

    @Test
    void deveBloquearGerenciamentoPorNaoAssinante() throws Exception {

        cadastroService.cadastrarVinculado(
                assinante.getId(),
                new CadastroVinculadoRequest(
                        "Bruno", "bruno@example.com", 20,
                        "Senha55!Teste", false
                )
        );

        Sessao sessao = login("bruno@example.com");

        mvc.perform(
                        patch("/conta/plano")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"plano":"PREMIUM"}
                                        """)
                )
                .andExpect(status().isForbidden());

        mvc.perform(
                        delete("/conta")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void deveGerenciarPropriaContaPelaApi() throws Exception {

        // O helper também confere a troca do ID da sessão no login.
        Sessao sessao = login("ana@example.com");

        MvcResult cadastro = mvc.perform(
                        post("/conta/usuarios")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dadosVinculado("bruno@example.com"))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("NAO_ASSINANTE"))
                .andReturn();

        Number id = JsonPath.read(
                cadastro.getResponse().getContentAsString(),
                "$.id"
        );

        mvc.perform(
                        patch("/conta/plano")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"plano":"PREMIUM"}
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plano").value("PREMIUM"));

        mvc.perform(
                        delete("/conta/usuarios/{id}", id.longValue())
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                )
                .andExpect(status().isNoContent());

        assertFalse(usuarioRepository.existsById(id.longValue()));

        mvc.perform(
                        delete("/conta")
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                )
                .andExpect(status().isNoContent());

        assertEquals(0L, contaRepository.count());
        assertEquals(0L, usuarioRepository.count());
    }

    @Test
    void deveBloquearRemocaoEmOutraContaPelaApi() throws Exception {

        Usuario outroAssinante = cadastroService.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Carlos", "carlos@example.com", 40,
                        "Senha55!Teste", Plano.STANDARD
                )
        );

        Usuario outroVinculado = cadastroService.cadastrarVinculado(
                outroAssinante.getId(),
                new CadastroVinculadoRequest(
                        "Daniel", "daniel@example.com", 20,
                        "Senha55!Teste", false
                )
        );

        Sessao sessao = login("ana@example.com");

        mvc.perform(
                        delete("/conta/usuarios/{id}", outroVinculado.getId())
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                )
                .andExpect(status().isForbidden());

        assertTrue(usuarioRepository.existsById(
                outroVinculado.getId()
        ));
    }

    @Test
    void deveRejeitarSessaoDeUsuarioQueFoiExcluido() throws Exception {

        Usuario vinculado = cadastroService.cadastrarVinculado(
                assinante.getId(),
                new CadastroVinculadoRequest(
                        "Bruno", "bruno@example.com", 20,
                        "Senha55!Teste", false
                )
        );

        Sessao sessaoVinculado = login("bruno@example.com");

        gerenciamentoRemover(vinculado.getId());

        // A sessão antiga não deve autorizar um usuário excluído.
        mvc.perform(
                        post("/conta/usuarios")
                                .session(sessaoVinculado.http())
                                .header("X-CSRF-TOKEN", sessaoVinculado.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(dadosVinculado("outro@example.com"))
                )
                .andExpect(status().isUnauthorized());
    }

    private void gerenciamentoRemover(Long vinculadoId) throws Exception {

        Sessao sessao = login("ana@example.com");

        mvc.perform(
                        delete("/conta/usuarios/{id}", vinculadoId)
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                )
                .andExpect(status().isNoContent());
    }

    /**
     * Faz login real e obtém um novo token CSRF após autenticar.
     */
    private Sessao login(String email) throws Exception {

        Sessao anterior = csrf(null);
        String idAnterior = anterior.http().getId();

        MvcResult resultado = mvc.perform(
                        post("/auth/login")
                                .session(anterior.http())

                                // Simula o cliente apresentando o identificador
                                // válido da sessão obtida antes do login.
                                .with(request -> {
                                    request.setRequestedSessionId(idAnterior);
                                    request.setRequestedSessionIdValid(true);
                                    return request;
                                })

                                .header("X-CSRF-TOKEN", anterior.csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {
                                      "email": "%s",
                                      "senha": "Senha55!Teste"
                                    }
                                    """.formatted(email))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senhaHash").doesNotExist())
                .andReturn();

        MockHttpSession autenticada =
                (MockHttpSession) resultado.getRequest().getSession(false);

        assertNotNull(autenticada);

        // A alteração do ID deve ser realizada pelo código da aplicação.
        assertNotEquals(idAnterior, autenticada.getId());

        // Após o login, obtém o token CSRF da sessão autenticada.
        return csrf(autenticada);
    }

    private Sessao csrf(MockHttpSession existente) throws Exception {

        var requisicao = get("/auth/csrf")
                .accept(MediaType.APPLICATION_JSON);

        if (existente != null) {
            requisicao.session(existente);
        }

        MvcResult resultado = mvc.perform(requisicao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andReturn();

        String token = JsonPath.read(
                resultado.getResponse().getContentAsString(),
                "$.token"
        );

        MockHttpSession sessao =
                (MockHttpSession) resultado.getRequest().getSession(false);

        assertNotNull(sessao);
        assertNotNull(token);

        return new Sessao(sessao, token);
    }

    private String dadosVinculado(String email) {

        return """
                {
                  "nome": "Bruno",
                  "email": "%s",
                  "idade": 20,
                  "senha": "Senha55!Teste",
                  "autorizadoConteudoAdulto": false
                }
                """.formatted(email);
    }

    private void limparDados() {
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
    }

    private record Sessao(MockHttpSession http, String csrf) {
    }
}
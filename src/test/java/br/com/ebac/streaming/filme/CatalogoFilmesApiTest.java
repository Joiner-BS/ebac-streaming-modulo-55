package br.com.ebac.streaming.filme;

import br.com.ebac.streaming.dominio.Plano;

import br.com.ebac.streaming.conta.ContaRepository;
import br.com.ebac.streaming.conta.GerenciamentoContaService;
import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import br.com.ebac.streaming.usuario.*;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CatalogoFilmesApiTest {

    private static final String SENHA = "Senha55!Teste";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CadastroUsuarioService cadastroUsuarioService;

    @Autowired
    private GerenciamentoContaService gerenciamentoContaService;

    @Autowired
    private HistoricoVisualizacaoRepository historicoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private FilmeRepository filmeRepository;

    @BeforeEach
    void preparar() {
        limparBanco();

        // Um filme para cada combinação de plano mínimo e classificação.
        // Isso permite verificar os dois filtros na mesma requisição.
        for (Plano plano : Plano.values()) {
            for (int classificacao : List.of(0, 12, 16, 18)) {
                filmeRepository.save(
                        new Filme(
                                plano.name() + "-" + classificacao,
                                classificacao,
                                Set.of("Aventura"),
                                plano,
                                0
                        )
                );
            }
        }
    }

    @AfterEach
    void limparBanco() {
        // A ordem respeita as chaves estrangeiras.
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
        filmeRepository.deleteAll();
    }

    @ParameterizedTest(
            name = "{index}: plano={0}, idade={1}, autorização={2}"
    )
    @CsvSource(
            delimiter = '|',
            value = {
                    "BASIC | 18 | false | BASIC-0;BASIC-12;BASIC-16;BASIC-18",
                    "STANDARD | 30 | false | BASIC-0;BASIC-12;BASIC-16;BASIC-18;STANDARD-0;STANDARD-12;STANDARD-16;STANDARD-18",
                    "PREMIUM | 30 | false | BASIC-0;BASIC-12;BASIC-16;BASIC-18;STANDARD-0;STANDARD-12;STANDARD-16;STANDARD-18;PREMIUM-0;PREMIUM-12;PREMIUM-16;PREMIUM-18",
                    "STANDARD | 11 | false | BASIC-0;BASIC-12;STANDARD-0;STANDARD-12",
                    "PREMIUM | 11 | true | BASIC-0;BASIC-12;STANDARD-0;STANDARD-12;PREMIUM-0;PREMIUM-12",
                    "STANDARD | 12 | false | BASIC-0;BASIC-12;BASIC-16;STANDARD-0;STANDARD-12;STANDARD-16",
                    "PREMIUM | 17 | false | BASIC-0;BASIC-12;BASIC-16;STANDARD-0;STANDARD-12;STANDARD-16;PREMIUM-0;PREMIUM-12;PREMIUM-16",
                    "STANDARD | 17 | true | BASIC-0;BASIC-12;BASIC-16;BASIC-18;STANDARD-0;STANDARD-12;STANDARD-16;STANDARD-18",
                    "PREMIUM | 17 | true | BASIC-0;BASIC-12;BASIC-16;BASIC-18;STANDARD-0;STANDARD-12;STANDARD-16;STANDARD-18;PREMIUM-0;PREMIUM-12;PREMIUM-16;PREMIUM-18"
            }
    )
    void deveFiltrarCatalogoEFormatarResposta(
            Plano plano,
            int idade,
            boolean autorizado,
            String titulosEsperados
    ) throws Exception {

        // Menores são cadastrados como vinculados a um assinante adulto.
        // Os vinculados utilizam o plano da conta do assinante.
        Usuario assinante = criarAssinante(
                plano,
                idade >= 18 ? idade : 30
        );

        String emailLogin = assinante.getEmail();

        if (idade < 18) {
            Usuario vinculado = cadastroUsuarioService.cadastrarVinculado(
                    assinante.getId(),
                    new CadastroVinculadoRequest(
                            "Perfil de teste",
                            "perfil@example.com",
                            idade,
                            SENHA,
                            autorizado
                    )
            );

            emailLogin = vinculado.getEmail();
        }

        Sessao sessao = login(emailLogin);

        MvcResult resultado = mvc.perform(
                        get("/filmes")
                                .session(sessao.http())
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$").isArray())
                .andReturn();

        List<Map<String, Object>> filmes = JsonPath.read(
                resultado.getResponse().getContentAsString(),
                "$"
        );

        Set<String> esperados =
                Set.of(titulosEsperados.split(";"));

        Set<String> recebidos = new HashSet<>();

        assertEquals(esperados.size(), filmes.size());

        for (Map<String, Object> filme : filmes) {
            String titulo = (String) filme.get("titulo");

            assertNotNull(titulo);
            recebidos.add(titulo);

            if (plano == Plano.PREMIUM) {
                // Premium deve receber somente o título.
                assertEquals(
                        Set.of("titulo"),
                        filme.keySet()
                );
            } else {
                // Basic e Standard também recebem o plano mínimo do filme.
                assertEquals(
                        Set.of("titulo", "planoMinimo"),
                        filme.keySet()
                );

                // Os títulos da massa de testes identificam o plano mínimo.
                String planoEsperado =
                        titulo.substring(0, titulo.indexOf('-'));

                assertEquals(
                        planoEsperado,
                        filme.get("planoMinimo")
                );
            }
        }

        // Compara os filmes sem exigir uma ordem de catálogo não especificada.
        assertEquals(esperados, recebidos);
    }

    @Test
    void deveRetornarListaVaziaQuandoNaoHaFilmes() throws Exception {
        filmeRepository.deleteAll();

        Usuario assinante = criarAssinante(Plano.STANDARD, 30);
        Sessao sessao = login(assinante.getEmail());

        mvc.perform(
                        get("/filmes")
                                .session(sessao.http())
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void deveExigirAutenticacaoParaConsultarCatalogo() throws Exception {
        mvc.perform(
                        get("/filmes")
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRejeitarSessaoDeUsuarioExcluido() throws Exception {
        Usuario assinante = criarAssinante(Plano.STANDARD, 30);

        Usuario vinculado = cadastroUsuarioService.cadastrarVinculado(
                assinante.getId(),
                new CadastroVinculadoRequest(
                        "Bruno",
                        "bruno@example.com",
                        15,
                        SENHA,
                        false
                )
        );

        Sessao sessao = login(vinculado.getEmail());

        // A sessão continua no teste, mas seu usuário deixa de existir no banco.
        gerenciamentoContaService.removerVinculado(
                assinante.getId(),
                vinculado.getId()
        );

        mvc.perform(
                        get("/filmes")
                                .session(sessao.http())
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isUnauthorized());
    }

    private Usuario criarAssinante(Plano plano, int idade) {
        return cadastroUsuarioService.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Ana",
                        "ana@example.com",
                        idade,
                        SENHA,
                        plano
                )
        );
    }

    private Sessao csrf(MockHttpSession existente) throws Exception {
        MockHttpServletRequestBuilder requisicao =
                get("/auth/csrf")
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

        assertNotNull(token);
        assertNotNull(sessao);

        return new Sessao(sessao, token);
    }

    private Sessao login(String email) throws Exception {
        Sessao anterior = csrf(null);
        String idAnterior = anterior.http().getId();

        MvcResult resultado = mvc.perform(
                        post("/auth/login")
                                .session(anterior.http())

                                // Reproduz a apresentação de uma sessão válida
                                // pelo cliente antes da autenticação.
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
                                          "senha": "%s"
                                        }
                                        """.formatted(email, SENHA))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.senhaHash").doesNotExist())
                .andReturn();

        MockHttpSession autenticada =
                (MockHttpSession) resultado.getRequest().getSession(false);

        assertNotNull(autenticada);
        assertNotEquals(idAnterior, autenticada.getId());

        // Obtém um token CSRF após a troca da identidade da sessão.
        return csrf(autenticada);
    }

    private record Sessao(
            MockHttpSession http,
            String csrf
    ) {
    }
}
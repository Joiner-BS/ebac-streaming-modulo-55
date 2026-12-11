package br.com.ebac.streaming.filme;

import br.com.ebac.streaming.dominio.Plano;

import br.com.ebac.streaming.conta.ContaRepository;
import br.com.ebac.streaming.conta.GerenciamentoContaService;
import br.com.ebac.streaming.historico.HistoricoVisualizacao;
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

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssistirHistoricoApiTest {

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

    private Usuario assinante;
    private Filme livre;

    @BeforeEach
    void preparar() {
        limparBanco();

        assinante = cadastroUsuarioService.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Ana",
                        "ana@example.com",
                        30,
                        SENHA,
                        Plano.STANDARD
                )
        );

        livre = filmeRepository.save(
                new Filme(
                        "Aventura livre",
                        0,
                        Set.of("Aventura"),
                        Plano.BASIC,
                        0
                )
        );
    }

    @AfterEach
    void limparBanco() {
        // Exclui primeiro os registros que possuem chaves estrangeiras.
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
        filmeRepository.deleteAll();
    }

    @Test
    void deveSimularDuracaoERegistrarVisualizacao() throws Exception {
        Filme filme = filmeRepository.save(
                new Filme(
                        "Filme de um segundo",
                        0,
                        Set.of("Aventura"),
                        Plano.BASIC,
                        1
                )
        );

        Sessao sessao = login(assinante.getEmail());

        long inicio = System.nanoTime();

        mvc.perform(
                        post("/filmes/{id}/assistir", filme.getId())
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Filme assistido."))
                .andExpect(jsonPath("$.filmeId").value(
                        filme.getId().intValue()
                ))
                .andExpect(jsonPath("$.titulo").value(filme.getTitulo()))
                .andExpect(jsonPath("$.duracaoSegundos").value(1));

        long decorrido = System.nanoTime() - inicio;

        // A requisição não deve concluir antes da duração simulada.
        assertTrue(
                decorrido >= Duration.ofSeconds(1).toNanos(),
                "A duração do filme deve ser simulada antes da resposta."
        );

        assertEquals(1, historicoRepository.count());

        // Confere também a persistência por meio da API de histórico.
        mvc.perform(
                        get("/historico")
                                .session(sessao.http())
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].filmeId").value(
                        filme.getId().intValue()
                ))
                .andExpect(jsonPath("$.conteudo[0].titulo").value(
                        filme.getTitulo()
                ))
                .andExpect(jsonPath("$.conteudo[0].assistidoEm").isNotEmpty());
    }

    @Test
    void deveRegistrarCadaRepeticaoDoMesmoFilme() throws Exception {
        Sessao sessao = login(assinante.getEmail());

        for (int repeticao = 0; repeticao < 2; repeticao++) {
            mvc.perform(
                            post("/filmes/{id}/assistir", livre.getId())
                                    .session(sessao.http())
                                    .header("X-CSRF-TOKEN", sessao.csrf())
                    )
                    .andExpect(status().isOk());
        }

        assertEquals(2, historicoRepository.count());

        mvc.perform(
                        get("/historico")
                                .session(sessao.http())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.conteudo[0].filmeId").value(
                        livre.getId().intValue()
                ))
                .andExpect(jsonPath("$.conteudo[1].filmeId").value(
                        livre.getId().intValue()
                ));

        // Repetições precisam gerar registros diferentes.
        var registros = historicoRepository.findAll();

        assertNotEquals(
                registros.get(0).getId(),
                registros.get(1).getId()
        );
    }

    @ParameterizedTest
    @CsvSource({
            "BASIC,30,false,PREMIUM,0,403",
            "STANDARD,11,false,BASIC,16,403",
            "STANDARD,17,false,BASIC,18,403",
            "STANDARD,17,true,BASIC,18,200",
            "PREMIUM,30,false,PREMIUM,18,200"
    })
    void deveAplicarPlanoPerfilEAutorizacaoAoAssistir(
            Plano planoConta,
            int idade,
            boolean autorizado,
            Plano planoFilme,
            int classificacao,
            int statusEsperado
    ) throws Exception {

        gerenciamentoContaService.migrarPlano(
                assinante.getId(),
                planoConta
        );

        String email = assinante.getEmail();

        if (idade < 18) {
            Usuario vinculado = criarVinculado(idade, autorizado);
            email = vinculado.getEmail();
        }

        Filme filme = filmeRepository.save(
                new Filme(
                        "Conteúdo com restrição",
                        classificacao,
                        Set.of("Drama"),
                        planoFilme,
                        0
                )
        );

        Sessao sessao = login(email);

        mvc.perform(
                        post("/filmes/{id}/assistir", filme.getId())
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                                .accept(MediaType.APPLICATION_JSON)
                )
                .andExpect(status().is(statusEsperado))
                .andExpect(jsonPath("$.mensagem").isNotEmpty());

        // Uma tentativa bloqueada não pode gerar histórico.
        assertEquals(
                statusEsperado == 200 ? 1L : 0L,
                historicoRepository.count()
        );
    }

    @Test
    void deveRetornar404ParaFilmeInexistente() throws Exception {
        Sessao sessao = login(assinante.getEmail());

        mvc.perform(
                        post("/filmes/{id}/assistir", Long.MAX_VALUE)
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").isNotEmpty());

        assertEquals(0, historicoRepository.count());
    }

    @Test
    void deveExigirAutenticacaoNasDuasOperacoes() throws Exception {
        // Usa CSRF válido para verificar especificamente a ausência de login.
        Sessao anonima = csrf(null);

        mvc.perform(
                        post("/filmes/{id}/assistir", livre.getId())
                                .session(anonima.http())
                                .header("X-CSRF-TOKEN", anonima.csrf())
                )
                .andExpect(status().isUnauthorized());

        mvc.perform(
                        get("/historico")
                                .session(anonima.http())
                )
                .andExpect(status().isUnauthorized());

        assertEquals(0, historicoRepository.count());
    }

    @Test
    void deveExigirCsrfParaRegistrarVisualizacao() throws Exception {
        Sessao sessao = login(assinante.getEmail());

        mvc.perform(
                        post("/filmes/{id}/assistir", livre.getId())
                                .session(sessao.http())
                )
                .andExpect(status().isForbidden());

        assertEquals(0, historicoRepository.count());
    }

    @Test
    void devePaginarOrdenarEPreservarHistoricoIndividual() throws Exception {
        Usuario vinculado = criarVinculado(15, false);

        Filme outroFilme = filmeRepository.save(
                new Filme(
                        "Outra aventura",
                        0,
                        Set.of("Aventura"),
                        Plano.BASIC,
                        0
                )
        );

        Instant primeiroMomento = Instant.parse("2026-01-01T10:00:00Z");
        Instant segundoMomento = Instant.parse("2026-01-01T11:00:00Z");

        // Salva fora da ordem cronológica para verificar a ordenação da API.
        HistoricoVisualizacao segundo = historicoRepository.save(
                new HistoricoVisualizacao(
                        vinculado,
                        livre,
                        segundoMomento
                )
        );

        HistoricoVisualizacao primeiro = historicoRepository.save(
                new HistoricoVisualizacao(
                        vinculado,
                        outroFilme,
                        primeiroMomento
                )
        );

        // Mesmo instante do segundo: o ID será o critério de desempate.
        HistoricoVisualizacao terceiro = historicoRepository.save(
                new HistoricoVisualizacao(
                        vinculado,
                        livre,
                        segundoMomento
                )
        );

        // O histórico do assinante não pode aparecer para o vinculado.
        historicoRepository.save(
                new HistoricoVisualizacao(
                        assinante,
                        outroFilme,
                        primeiroMomento
                )
        );

        Sessao sessao = login(vinculado.getEmail());

        mvc.perform(
                        get("/historico")
                                .session(sessao.http())
                                .param("page", "0")
                                .param("size", "2")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.conteudo.length()").value(2))
                .andExpect(jsonPath("$.conteudo[0].id").value(
                        primeiro.getId().intValue()
                ))
                .andExpect(jsonPath("$.conteudo[1].id").value(
                        segundo.getId().intValue()
                ));

        mvc.perform(
                        get("/historico")
                                .session(sessao.http())
                                .param("page", "1")
                                .param("size", "2")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.conteudo.length()").value(1))
                .andExpect(jsonPath("$.conteudo[0].id").value(
                        terceiro.getId().intValue()
                ));
    }

    @Test
    void deveRetornarHistoricoVazioParaNovoUsuario() throws Exception {
        Sessao sessao = login(assinante.getEmail());

        mvc.perform(
                        get("/historico")
                                .session(sessao.http())
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(0))
                .andExpect(jsonPath("$.conteudo").isEmpty());
    }

    @Test
    void deveRejeitarSessaoDeUsuarioExcluidoNasDuasOperacoes()
            throws Exception {

        Usuario vinculado = criarVinculado(15, false);
        Sessao sessao = login(vinculado.getEmail());

        gerenciamentoContaService.removerVinculado(
                assinante.getId(),
                vinculado.getId()
        );

        mvc.perform(
                        post("/filmes/{id}/assistir", livre.getId())
                                .session(sessao.http())
                                .header("X-CSRF-TOKEN", sessao.csrf())
                )
                .andExpect(status().isUnauthorized());

        mvc.perform(
                        get("/historico")
                                .session(sessao.http())
                )
                .andExpect(status().isUnauthorized());

        assertEquals(0, historicoRepository.count());
    }

    private Usuario criarVinculado(int idade, boolean autorizado) {
        return cadastroUsuarioService.cadastrarVinculado(
                assinante.getId(),
                new CadastroVinculadoRequest(
                        "Bruno",
                        "bruno@example.com",
                        idade,
                        SENHA,
                        autorizado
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

        return csrf(autenticada);
    }

    private record Sessao(
            MockHttpSession http,
            String csrf
    ) {
    }
}
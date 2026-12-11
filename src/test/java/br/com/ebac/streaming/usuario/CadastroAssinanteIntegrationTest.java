package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.conta.Conta;
import br.com.ebac.streaming.conta.ContaRepository;
import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica o cadastro com serviço, repositórios, BCrypt
 * e PostgreSQL reais.
 *
 * Não utiliza @Transactional na classe: queremos observar
 * a confirmação e o rollback da transação do serviço.
 */
@SpringBootTest
@ActiveProfiles("test")
class CadastroAssinanteIntegrationTest {

    @Autowired
    private CadastroUsuarioService service;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private HistoricoVisualizacaoRepository historicoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void prepararBanco() {
        limparDados();
    }

    @AfterEach
    void limparBanco() {
        limparDados();
    }

    @Test
    void devePersistirContaEAssinanteComHashReal() {

        String senha = "Senha55!Teste";

        Usuario resultado = service.cadastrarAssinante(
                new CadastroAssinanteRequest(
                        "Ana",
                        "ANA@example.com",
                        18,
                        senha,
                        Plano.STANDARD
                )
        );

        // Consulta novamente para conferir os dados persistidos.
        Usuario salvo = usuarioRepository
                .findByEmail("ana@example.com")
                .orElseThrow();

        assertNotNull(resultado.getId());
        assertEquals(resultado.getId(), salvo.getId());
        assertEquals("Ana", salvo.getNome());
        assertEquals(18, salvo.getIdade());
        assertEquals(TipoUsuario.ASSINANTE, salvo.getTipo());
        assertEquals(Perfil.ADULTO, salvo.getPerfil());

        // Confere o hash real sem registrar a senha em logs.
        assertNotEquals(senha, salvo.getSenhaHash());
        assertTrue(salvo.getSenhaHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches(
                senha,
                salvo.getSenhaHash()
        ));
        assertFalse(passwordEncoder.matches(
                "OutraSenha55!",
                salvo.getSenhaHash()
        ));

        // A conta retornada pelo cadastro está disponível
        // porque foi criada no próprio fluxo do serviço.
        Long contaId = resultado.getConta().getId();

        Conta contaSalva = contaRepository.findById(contaId)
                .orElseThrow();

        assertEquals(Plano.STANDARD, contaSalva.getPlano());
        assertEquals(1L, contaRepository.count());
        assertEquals(1L, usuarioRepository.count());
    }

    @Test
    void deveRejeitarDuplicidadeSemCriarOutraConta() {

        CadastroAssinanteRequest dados =
                new CadastroAssinanteRequest(
                        "Ana",
                        "ana@example.com",
                        30,
                        "Senha55!Teste",
                        Plano.BASIC
                );

        service.cadastrarAssinante(dados);

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrarAssinante(dados)
        );

        assertEquals(HttpStatus.CONFLICT, excecao.getStatusCode());
        assertEquals(1L, contaRepository.count());
        assertEquals(1L, usuarioRepository.count());
    }

    @Test
    void deveDesfazerContaSePersistenciaDoUsuarioFalhar() {

        /*
         * Chama o serviço diretamente com nome nulo para provocar
         * uma falha de integridade ao salvar o usuário.
         *
         * Pela API, @Valid rejeitará essa entrada anteriormente.
         * Aqui, o objetivo é verificar o rollback da conta
         * criada antes da tentativa de salvar o usuário.
         */
        CadastroAssinanteRequest dados =
                new CadastroAssinanteRequest(
                        null,
                        "falha@example.com",
                        30,
                        "Senha55!Teste",
                        Plano.PREMIUM
                );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> service.cadastrarAssinante(dados)
        );

        // Não deve permanecer uma conta sem seu assinante.
        assertEquals(0L, contaRepository.count());
        assertEquals(0L, usuarioRepository.count());
    }

    /**
     * Respeita a ordem das dependências entre as tabelas.
     * Executado somente no banco exclusivo do perfil test.
     */
    private void limparDados() {
        historicoRepository.deleteAll();
        usuarioRepository.deleteAll();
        contaRepository.deleteAll();
    }
}
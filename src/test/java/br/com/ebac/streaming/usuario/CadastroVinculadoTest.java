package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.conta.Conta;
import br.com.ebac.streaming.conta.ContaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Testa o cadastro de vinculados sem Spring ou banco.
 */
@ExtendWith(MockitoExtension.class)
class CadastroVinculadoTest {

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private CadastroUsuarioService service;

    @ParameterizedTest
    @CsvSource({
            "STANDARD, 1",
            "PREMIUM, 3"
    })
    void deveCadastrarQuandoAssinantePossuiVaga(
            Plano plano,
            long quantidadeAtual) {

        Conta conta = prepararConta(plano, quantidadeAtual);

        when(passwordEncoder.encode("Senha55!Teste"))
                .thenReturn("hash-vinculado");

        when(usuarioRepository.save(any(Usuario.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        Usuario resultado = service.cadastrarVinculado(1L, dados());

        assertEquals("Bruno", resultado.getNome());
        assertEquals("bruno@example.com", resultado.getEmail());
        assertEquals(15, resultado.getIdade());
        assertEquals(TipoUsuario.NAO_ASSINANTE, resultado.getTipo());
        assertEquals(Perfil.ADOLESCENTE, resultado.getPerfil());
        assertTrue(resultado.isAutorizadoConteudoAdulto());
        assertEquals("hash-vinculado", resultado.getSenhaHash());
        assertSame(conta, resultado.getConta());

        verify(contaRepository).buscarPorIdComBloqueio(10L);
        verify(usuarioRepository).countByContaIdAndTipo(
                10L, TipoUsuario.NAO_ASSINANTE
        );
        verify(usuarioRepository).existsByEmail("bruno@example.com");
        verify(passwordEncoder).encode("Senha55!Teste");
        verify(usuarioRepository).save(resultado);

        // Um vinculado utiliza a conta existente.
        verify(contaRepository, never()).save(any(Conta.class));
    }

    @ParameterizedTest
    @CsvSource({
            "BASIC, 0",
            "STANDARD, 2",
            "PREMIUM, 4",
            "PREMIUM, 5"
    })
    void deveBloquearContaSemVaga(
            Plano plano,
            long quantidadeAtual) {

        prepararConta(plano, quantidadeAtual);

        assertStatus(
                HttpStatus.CONFLICT,
                () -> service.cadastrarVinculado(1L, dados())
        );

        verify(usuarioRepository, never()).save(any(Usuario.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void deveBloquearSolicitanteNaoAssinante() {

        Usuario vinculado = new Usuario(
                "Carlos", "carlos@example.com", 30,
                "hash", TipoUsuario.NAO_ASSINANTE,
                Perfil.ADULTO, false, new Conta(Plano.PREMIUM)
        );

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.of(vinculado));

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> service.cadastrarVinculado(1L, dados())
        );

        verifyNoInteractions(contaRepository, passwordEncoder);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void deveRejeitarSolicitanteInexistente() {

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> service.cadastrarVinculado(1L, dados())
        );

        verifyNoInteractions(contaRepository, passwordEncoder);
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void deveRejeitarEmailDuplicado() {

        prepararConta(Plano.STANDARD, 0);

        when(usuarioRepository.existsByEmail("bruno@example.com"))
                .thenReturn(true);

        assertStatus(
                HttpStatus.CONFLICT,
                () -> service.cadastrarVinculado(1L, dados())
        );

        verify(usuarioRepository, never()).save(any(Usuario.class));
        verifyNoInteractions(passwordEncoder);
    }

    /**
     * Prepara uma conta existente e seu assinante.
     */
    private Conta prepararConta(Plano plano, long quantidadeAtual) {

        Conta conta = new Conta(plano);

        // Simula o ID que seria gerado pelo banco.
        // Não acrescentamos um setter à entidade somente para o teste.
        ReflectionTestUtils.setField(conta, "id", 10L);

        Usuario assinante = new Usuario(
                "Ana", "ana@example.com", 30,
                "hash", TipoUsuario.ASSINANTE,
                Perfil.ADULTO, false, conta
        );

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.of(assinante));

        when(contaRepository.buscarPorIdComBloqueio(10L))
                .thenReturn(Optional.of(conta));

        when(usuarioRepository.countByContaIdAndTipo(
                10L, TipoUsuario.NAO_ASSINANTE
        )).thenReturn(quantidadeAtual);

        return conta;
    }

    private CadastroVinculadoRequest dados() {

        return new CadastroVinculadoRequest(
                "Bruno", "BRUNO@example.com", 15,
                "Senha55!Teste", true
        );
    }

    private void assertStatus(
            HttpStatus esperado,
            org.junit.jupiter.api.function.Executable operacao) {

        ResponseStatusException excecao = assertThrows(
                ResponseStatusException.class,
                operacao
        );

        assertEquals(esperado, excecao.getStatusCode());
    }
}
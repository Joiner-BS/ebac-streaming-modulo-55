package br.com.ebac.streaming.conta;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import br.com.ebac.streaming.usuario.Usuario;
import br.com.ebac.streaming.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Testa as permissões e a sequência de exclusão.
 */
@ExtendWith(MockitoExtension.class)
class RemocaoVinculadoTest {

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private HistoricoVisualizacaoRepository historicoRepository;

    @InjectMocks
    private GerenciamentoContaService service;

    @Test
    void deveRemoverVinculadoDaPropriaConta() {

        Conta conta = prepararAssinante();

        Usuario vinculado = usuario(
                TipoUsuario.NAO_ASSINANTE,
                conta
        );

        when(usuarioRepository.findById(2L))
                .thenReturn(Optional.of(vinculado));

        service.removerVinculado(1L, 2L);

        // O histórico deve ser removido antes do usuário.
        var ordem = inOrder(
                historicoRepository,
                usuarioRepository
        );

        ordem.verify(historicoRepository).deleteByUsuarioId(2L);
        ordem.verify(usuarioRepository).delete(vinculado);

        verify(contaRepository).buscarPorIdComBloqueio(10L);
        verify(contaRepository, never()).delete(any(Conta.class));
    }

    @Test
    void deveBloquearSolicitanteNaoAssinante() {

        Usuario solicitante = usuario(
                TipoUsuario.NAO_ASSINANTE,
                conta(10L)
        );

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.of(solicitante));

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> service.removerVinculado(1L, 2L)
        );

        verifyNoInteractions(contaRepository);
        verificarAusenciaDeExclusoes();
    }

    @Test
    void deveBloquearRemocaoDeUsuarioDeOutraConta() {

        prepararAssinante();

        Usuario outroUsuario = usuario(
                TipoUsuario.NAO_ASSINANTE,
                conta(20L)
        );

        when(usuarioRepository.findById(2L))
                .thenReturn(Optional.of(outroUsuario));

        assertStatus(
                HttpStatus.FORBIDDEN,
                () -> service.removerVinculado(1L, 2L)
        );

        verificarAusenciaDeExclusoes();
    }

    @Test
    void deveBloquearRemocaoDeAssinantePelaOperacaoDeVinculados() {

        Conta conta = prepararAssinante();

        when(usuarioRepository.findById(2L))
                .thenReturn(Optional.of(
                        usuario(TipoUsuario.ASSINANTE, conta)
                ));

        assertStatus(
                HttpStatus.CONFLICT,
                () -> service.removerVinculado(1L, 2L)
        );

        verificarAusenciaDeExclusoes();
    }

    @Test
    void deveRejeitarVinculadoInexistente() {

        prepararAssinante();

        when(usuarioRepository.findById(2L))
                .thenReturn(Optional.empty());

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> service.removerVinculado(1L, 2L)
        );

        verificarAusenciaDeExclusoes();
    }

    @Test
    void deveRejeitarSolicitanteInexistente() {

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertStatus(
                HttpStatus.NOT_FOUND,
                () -> service.removerVinculado(1L, 2L)
        );

        verifyNoInteractions(contaRepository);
        verificarAusenciaDeExclusoes();
    }

    private Conta prepararAssinante() {

        Conta conta = conta(10L);

        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.of(
                        usuario(TipoUsuario.ASSINANTE, conta)
                ));

        when(contaRepository.buscarPorIdComBloqueio(10L))
                .thenReturn(Optional.of(conta));

        return conta;
    }

    private Conta conta(Long id) {

        Conta conta = new Conta(Plano.STANDARD);
        ReflectionTestUtils.setField(conta, "id", id);

        return conta;
    }

    private Usuario usuario(TipoUsuario tipo, Conta conta) {

        return new Usuario(
                "Usuario",
                "usuario@example.com",
                30,
                "hash",
                tipo,
                Perfil.ADULTO,
                false,
                conta
        );
    }

    private void verificarAusenciaDeExclusoes() {

        verifyNoInteractions(historicoRepository);
        verify(usuarioRepository, never()).delete(any(Usuario.class));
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
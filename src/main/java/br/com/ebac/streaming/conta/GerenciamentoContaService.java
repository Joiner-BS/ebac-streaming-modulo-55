package br.com.ebac.streaming.conta;

import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.TipoUsuario;

import br.com.ebac.streaming.historico.HistoricoVisualizacaoRepository;
import br.com.ebac.streaming.usuario.Usuario;
import br.com.ebac.streaming.usuario.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Coordena remoção de vinculados, migração e encerramento.
 */
@Service
public class GerenciamentoContaService {

    private final ContaRepository contaRepository;
    private final UsuarioRepository usuarioRepository;
    private final HistoricoVisualizacaoRepository historicoRepository;

    public GerenciamentoContaService(
            ContaRepository contaRepository,
            UsuarioRepository usuarioRepository,
            HistoricoVisualizacaoRepository historicoRepository) {

        this.contaRepository = contaRepository;
        this.usuarioRepository = usuarioRepository;
        this.historicoRepository = historicoRepository;
    }

    /**
     * Remove um não assinante da própria conta.
     */
    @Transactional
    public void removerVinculado(
            Long solicitanteId,
            Long vinculadoId) {

        Usuario assinante = buscarAssinante(solicitanteId);
        Conta conta = bloquearConta(assinante);

        Usuario vinculado = usuarioRepository.findById(vinculadoId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário vinculado não encontrado."
                ));

        if (!conta.getId().equals(vinculado.getConta().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "O usuário não pertence à sua conta."
            );
        }

        if (vinculado.getTipo() != TipoUsuario.NAO_ASSINANTE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Esta operação permite remover somente não assinantes."
            );
        }

        historicoRepository.deleteByUsuarioId(vinculadoId);
        usuarioRepository.delete(vinculado);
    }

    /**
     * Altera o plano da própria conta.
     *
     * Upgrade preserva os vinculados.
     * Downgrade exclui todos os vinculados e seus históricos.
     * Solicitar o plano atual não provoca exclusões.
     */
    @Transactional
    public Conta migrarPlano(Long solicitanteId, Plano novoPlano) {

        if (novoPlano == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O novo plano é obrigatório."
            );
        }

        Usuario assinante = buscarAssinante(solicitanteId);
        Conta conta = bloquearConta(assinante);

        Plano planoAtual = conta.getPlano();

        if (planoAtual == novoPlano) {
            return conta;
        }

        // Se o plano atual permite o nível do novo plano,
        // e eles são diferentes, a mudança é um downgrade.
        boolean downgrade = planoAtual.permiteAcesso(novoPlano);

        if (downgrade) {
            excluirVinculados(conta.getId());
        }

        conta.alterarPlano(novoPlano);

        /*
         * A conta está gerenciada pelo JPA.
         * A alteração será persistida ao confirmar a transação,
         * sem necessidade de chamar save novamente.
         */
        return conta;
    }

    /**
     * Encerra a própria conta, excluindo seus usuários e históricos.
     * Os filmes não são excluídos.
     */
    @Transactional
    public void encerrarConta(Long solicitanteId) {

        Usuario assinante = buscarAssinante(solicitanteId);
        Conta conta = bloquearConta(assinante);

        excluirVinculados(conta.getId());

        historicoRepository.deleteByUsuarioId(assinante.getId());
        usuarioRepository.delete(assinante);

        // A conta é removida depois de seus usuários.
        contaRepository.delete(conta);
    }

    /**
     * Identifica o solicitante e exige o tipo ASSINANTE.
     */
    private Usuario buscarAssinante(Long solicitanteId) {

        Usuario solicitante = usuarioRepository.findById(solicitanteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário solicitante não encontrado."
                ));

        if (solicitante.getTipo() != TipoUsuario.ASSINANTE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Somente o assinante pode administrar a conta."
            );
        }

        return solicitante;
    }

    /**
     * Coordena as alterações da mesma conta com o bloqueio
     * também utilizado no cadastro de vinculados.
     */
    private Conta bloquearConta(Usuario assinante) {

        return contaRepository.buscarPorIdComBloqueio(
                        assinante.getConta().getId()
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Conta não encontrada."
                ));
    }

    /**
     * Executado dentro da transação da operação pública.
     * Remove somente os não assinantes da conta informada.
     */
    private void excluirVinculados(Long contaId) {

        List<Usuario> vinculados =
                usuarioRepository.findByContaIdAndTipoOrderByIdAsc(
                        contaId,
                        TipoUsuario.NAO_ASSINANTE
                );

        for (Usuario vinculado : vinculados) {
            historicoRepository.deleteByUsuarioId(vinculado.getId());
            usuarioRepository.delete(vinculado);
        }
    }
}
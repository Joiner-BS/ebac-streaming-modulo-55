package br.com.ebac.streaming.historico;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Disponibiliza a persistência e a consulta do histórico.
 */
public interface HistoricoVisualizacaoRepository
        extends JpaRepository<HistoricoVisualizacao, Long> {

    /**
     * Consulta o histórico em ordem cronológica.
     * O ID desempata registros com o mesmo instante.
     *
     * Cada visualização permanece como um registro separado.
     * Pageable limita a quantidade de registros por página.
     *
     * EntityGraph carrega o filme necessário para montar a resposta.
     */
    @EntityGraph(attributePaths = "filme")
    Page<HistoricoVisualizacao> findByUsuarioIdOrderByAssistidoEmAscIdAsc(
            Long usuarioId,
            Pageable pageable
    );

    /**
     * Remove o histórico de um usuário que será excluído.
     * Será chamado dentro da transação do serviço.
     */
    void deleteByUsuarioId(Long usuarioId);
}
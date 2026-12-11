package br.com.ebac.streaming.historico;

import br.com.ebac.streaming.filme.Filme;
import br.com.ebac.streaming.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Representa uma reprodução concluída por um usuário.
 *
 * Não existe restrição de unicidade entre usuário e filme:
 * visualizações repetidas geram registros diferentes.
 */
@Entity
@Table(name = "historico_visualizacoes")
public class HistoricoVisualizacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Um usuário pode possuir várias visualizações.
    // Excluir o histórico não deve excluir o usuário.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    // Um filme pode aparecer em várias visualizações.
    // Excluir o histórico não deve excluir o filme.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "filme_id", nullable = false)
    private Filme filme;

    // Instante em que a reprodução foi concluída.
    @Column(name = "assistido_em", nullable = false)
    private Instant assistidoEm;

    // Construtor exigido pelo JPA.
    protected HistoricoVisualizacao() {
    }

    /**
     * Recebe os dados de uma reprodução concluída.
     *
     * O instante é recebido explicitamente para permitir
     * controle do relógio nos testes.
     */
    public HistoricoVisualizacao(
            Usuario usuario,
            Filme filme,
            Instant assistidoEm) {

        this.usuario = usuario;
        this.filme = filme;
        this.assistidoEm = assistidoEm;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Filme getFilme() {
        return filme;
    }

    public Instant getAssistidoEm() {
        return assistidoEm;
    }
}
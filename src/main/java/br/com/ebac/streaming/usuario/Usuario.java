package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;
import br.com.ebac.streaming.conta.Conta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Representa um assinante ou usuário vinculado a uma conta.
 *
 * TipoUsuario define sua responsabilidade na conta.
 * Perfil define suas permissões por faixa etária.
 */
@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    // Será utilizado como identificação no login.
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false)
    private int idade;

    // Somente o hash será persistido.
    @Column(name = "senha_hash", nullable = false, length = 255)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoUsuario tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Perfil perfil;

    // A política de acesso considera esta autorização
    // somente para adolescentes.
    @Column(name = "autorizado_conteudo_adulto", nullable = false)
    private boolean autorizadoConteudoAdulto;

    /*
     * Vários usuários pertencem à mesma conta.
     * Não há cascade: excluir um usuário não exclui a conta.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private Conta conta;

    // Construtor exigido pelo JPA.
    protected Usuario() {
    }

    /**
     * Recebe os dados preparados pelo serviço de cadastro.
     *
     * O serviço calculará o perfil pela idade, gerará o hash
     * e validará tipo, conta e cota antes da persistência.
     * O cliente da API não escolherá livremente o perfil.
     */
    public Usuario(
            String nome,
            String email,
            int idade,
            String senhaHash,
            TipoUsuario tipo,
            Perfil perfil,
            boolean autorizadoConteudoAdulto,
            Conta conta) {

        this.nome = nome;
        this.email = email;
        this.idade = idade;
        this.senhaHash = senhaHash;
        this.tipo = tipo;
        this.perfil = perfil;
        this.autorizadoConteudoAdulto = autorizadoConteudoAdulto;
        this.conta = conta;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public int getIdade() {
        return idade;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public TipoUsuario getTipo() {
        return tipo;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public boolean isAutorizadoConteudoAdulto() {
        return autorizadoConteudoAdulto;
    }

    public Conta getConta() {
        return conta;
    }
}
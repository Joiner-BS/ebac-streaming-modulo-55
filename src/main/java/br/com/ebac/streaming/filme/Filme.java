package br.com.ebac.streaming.filme;

import br.com.ebac.streaming.dominio.Plano;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Representa um filme do catálogo.
 */
@Entity
@Table(name = "filmes")
public class Filme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String titulo;

    // Valores previstos no projeto: 0, 12, 16 ou 18.
    @Column(name = "classificacao_etaria", nullable = false)
    private int classificacaoEtaria;

    /*
     * Permite associar vários gêneros ao mesmo filme.
     * Os valores serão armazenados em uma tabela auxiliar.
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "filme_generos",
            joinColumns = @JoinColumn(name = "filme_id")
    )
    @Column(name = "genero", nullable = false, length = 50)
    private Set<String> generos = new HashSet<>();

    // Define o plano mínimo necessário para acessar o filme.
    @Enumerated(EnumType.STRING)
    @Column(name = "plano_minimo", nullable = false, length = 20)
    private Plano planoMinimo;

    // Duração da simulação, de 0 a 10 segundos.
    @Column(name = "duracao_segundos", nullable = false)
    private int duracaoSegundos;

    // Construtor exigido pelo JPA.
    protected Filme() {
    }

    /**
     * Monta o filme com os dados preparados para cadastro.
     * As regras de classificação e duração serão validadas
     * no fluxo responsável por criar o catálogo.
     */
    public Filme(
            String titulo,
            int classificacaoEtaria,
            Set<String> generos,
            Plano planoMinimo,
            int duracaoSegundos) {

        this.titulo = titulo;
        this.classificacaoEtaria = classificacaoEtaria;

        // Copia a coleção para que alterações na coleção recebida
        // não modifiquem os gêneros deste objeto.
        this.generos = new HashSet<>(generos);

        this.planoMinimo = planoMinimo;
        this.duracaoSegundos = duracaoSegundos;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public int getClassificacaoEtaria() {
        return classificacaoEtaria;
    }

    public Set<String> getGeneros() {
        return Collections.unmodifiableSet(generos);
    }

    public Plano getPlanoMinimo() {
        return planoMinimo;
    }

    public int getDuracaoSegundos() {
        return duracaoSegundos;
    }
}
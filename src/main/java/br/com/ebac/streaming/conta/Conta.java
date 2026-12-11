package br.com.ebac.streaming.conta;

import br.com.ebac.streaming.dominio.Plano;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Representa a conta e seu plano compartilhado.
 */
@Entity
@Table(name = "contas")
public class Conta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Plano plano;

    protected Conta() {
    }

    public Conta(Plano plano) {
        this.plano = plano;
    }

    public Long getId() {
        return id;
    }

    public Plano getPlano() {
        return plano;
    }

    /**
     * Altera o plano após o serviço aplicar as regras da migração.
     */
    public void alterarPlano(Plano novoPlano) {

        if (novoPlano == null) {
            throw new IllegalArgumentException(
                    "O novo plano é obrigatório."
            );
        }

        this.plano = novoPlano;
    }
}
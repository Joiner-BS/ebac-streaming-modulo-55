package br.com.ebac.streaming.conta;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Disponibiliza persistência e bloqueio transacional da conta.
 */
public interface ContaRepository extends JpaRepository<Conta, Long> {

    /**
     * Bloqueia a conta para coordenar operações que alteram
     * sua cota ou seu plano.
     * Deve ser chamado dentro de uma transação.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Conta c WHERE c.id = :id")
    Optional<Conta> buscarPorIdComBloqueio(@Param("id") Long id);
}
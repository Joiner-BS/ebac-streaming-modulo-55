package br.com.ebac.streaming.filme;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Disponibiliza as operações de persistência do catálogo.
 */
public interface FilmeRepository extends JpaRepository<Filme, Long> {
}
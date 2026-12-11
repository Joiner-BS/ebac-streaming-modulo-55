package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.dominio.TipoUsuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Disponibiliza consultas de usuários e vínculos com contas.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // Localiza o usuário para autenticação.
    Optional<Usuario> findByEmail(String email);

    // Verifica duplicidade antes do cadastro.
    boolean existsByEmail(String email);

    // Conta usuários de determinado tipo na conta.
    // Será utilizado para conferir a cota de não assinantes.
    long countByContaIdAndTipo(Long contaId, TipoUsuario tipo);

    // Localiza os usuários vinculados para operações de gerenciamento.
    List<Usuario> findByContaIdAndTipoOrderByIdAsc(
            Long contaId,
            TipoUsuario tipo
    );

    // Consulta somente o ID da conta, sem carregar a entidade Usuario.
    // Permite bloquear a conta antes de carregar e conferir novamente o usuário.
    @Query("SELECT u.conta.id FROM Usuario u WHERE u.id = :usuarioId")
    Optional<Long> buscarContaIdPorUsuarioId(
            @Param("usuarioId") Long usuarioId
    );

}
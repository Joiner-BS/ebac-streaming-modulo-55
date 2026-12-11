package br.com.ebac.streaming.usuario;

import br.com.ebac.streaming.conta.Conta;
import br.com.ebac.streaming.dominio.Plano;
import br.com.ebac.streaming.dominio.Perfil;
import br.com.ebac.streaming.dominio.TipoUsuario;


// Resposta pública: não contém senha nem hash.
public record UsuarioResponse(
        Long id,
        String nome,
        String email,
        int idade,
        TipoUsuario tipo,
        Perfil perfil,
        boolean autorizadoConteudoAdulto,
        Long contaId,
        Plano plano
) {

    // Converte a entidade sem expor suas informações de autenticação.
    public static UsuarioResponse de(Usuario usuario) {
        Conta conta = usuario.getConta();

        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getIdade(),
                usuario.getTipo(),
                usuario.getPerfil(),
                usuario.isAutorizadoConteudoAdulto(),
                conta.getId(),
                conta.getPlano()
        );
    }
}
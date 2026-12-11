package br.com.ebac.streaming.dominio;

/**
 * Define a responsabilidade do usuário na conta.
 *
 * O tipo não substitui o perfil etário:
 * um não assinante pode ser infantil, adolescente ou adulto.
 */
public enum TipoUsuario {

    ASSINANTE,
    NAO_ASSINANTE
}
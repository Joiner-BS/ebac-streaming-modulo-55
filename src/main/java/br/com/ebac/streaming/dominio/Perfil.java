package br.com.ebac.streaming.dominio;

/**
 * Define a classificação do usuário e suas permissões etárias.
 */
public enum Perfil {

    INFANTIL,
    ADOLESCENTE,
    ADULTO;

    /**
     * Classifica o usuário conforme sua idade.
     */
    public static Perfil porIdade(int idade) {

        if (idade < 0) {
            throw new IllegalArgumentException(
                    "A idade não pode ser negativa."
            );
        }

        if (idade < 12) {
            return INFANTIL;
        }

        if (idade < 18) {
            return ADOLESCENTE;
        }

        return ADULTO;
    }

    /**
     * Verifica a permissão etária para assistir ao filme.
     *
     * A permissão por plano será verificada separadamente.
     */
    public boolean permiteClassificacao(
            int classificacaoEtaria,
            boolean autorizadoConteudoAdulto) {

        // Somente estas classificações fazem parte do projeto.
        if (classificacaoEtaria != 0
                && classificacaoEtaria != 12
                && classificacaoEtaria != 16
                && classificacaoEtaria != 18) {

            throw new IllegalArgumentException(
                    "A classificação deve ser 0, 12, 16 ou 18."
            );
        }

        return switch (this) {

            // Conforme os slides, crianças acessam filmes 0 e 12.
            // A autorização especial não altera essa regra.
            case INFANTIL -> classificacaoEtaria <= 12;

            // Adolescentes acessam filmes 18 somente com autorização.
            case ADOLESCENTE ->
                    classificacaoEtaria <= 16
                            || autorizadoConteudoAdulto;

            // Adultos acessam todas as classificações válidas.
            case ADULTO -> true;
        };
    }
}
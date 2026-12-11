package br.com.ebac.streaming.dominio;

/**
 * Define as cotas de compartilhamento e o nível de acesso
 * de cada plano.
 */
public enum Plano {

    BASIC(0, 1),
    STANDARD(2, 2),
    PREMIUM(4, 3);

    private final int limiteVinculados;
    private final int nivelAcesso;

    /**
     * Os valores são definidos explicitamente para que as regras
     * não dependam da posição das constantes no enum.
     */
    Plano(int limiteVinculados, int nivelAcesso) {
        this.limiteVinculados = limiteVinculados;
        this.nivelAcesso = nivelAcesso;
    }

    /**
     * Quantidade máxima de usuários adicionais.
     * O assinante não entra nessa contagem.
     */
    public int limiteVinculados() {
        return limiteVinculados;
    }

    /**
     * Permite acessar filmes do mesmo nível ou de nível inferior.
     *
     * @throws IllegalArgumentException quando o plano mínimo
     *                                  não for informado
     */
    public boolean permiteAcesso(Plano planoMinimo) {

        if (planoMinimo == null) {
            throw new IllegalArgumentException(
                    "O plano mínimo do filme é obrigatório."
            );
        }

        return this.nivelAcesso >= planoMinimo.nivelAcesso;
    }
}
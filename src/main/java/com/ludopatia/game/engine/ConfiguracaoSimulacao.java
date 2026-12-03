package com.ludopatia.game.engine;

/** Parâmetros da v3 (Apêndice B); hipóteses de balanceamento centralizadas. */
public final class ConfiguracaoSimulacao {
    public static final double SEGUNDOS_POR_CICLO = 1.0; // Modifiquei para 1 segundo para fins de debug
    public static final int CICLOS_MAXIMOS = 450;
    public static final int PAISES_PARA_VITORIA = 4;
    public static final double PROPORCAO_DOMINIO = 0.20;
    public static final double PROPORCAO_SEMENTE = 0.01;
    public static final double GATILHO_EXPANSAO = 0.70;
    public static final double LAMBDA_REACAO = 1.2;
    public static final double MU_REACAO = 0.2;
    public static final double REDUCAO_REACAO_RESISTENCIA = 0.8;
    public static final double BONUS_MAXIMO = 0.5;

    private ConfiguracaoSimulacao() { }

    public enum Transicao {
        EXPOSICAO(0.078, 8, 0.703, true),
        CONVERSAO(0.078, 8, 0.756, true),
        RETENCAO(0.0585, 8, 0.678, true),
        AGRAVAMENTO(0.0585, 8, 0.609, true),
        RECUPERACAO(0.02, 7.5, 0.100, false),
        CONSCIENTIZACAO(0.001, 7.5, 0.4875, false),
        FALENCIA(0.03, 10, -0.317, true),
        EXPANSAO(0.10, 12, 0.35, null);

        public final double pmax;
        public final double k;
        public final double x0;
        /** null = reação não se aplica (expansão). */
        public final Boolean prejudicial;

        Transicao(double pmax, double k, double x0, Boolean prejudicial) {
            this.pmax = pmax;
            this.k = k;
            this.x0 = x0;
            this.prejudicial = prejudicial;
        }
    }

    static {
        // Apenas probabilidades que competem pelo MESMO compartimento.
        validarSoma(Transicao.EXPOSICAO, Transicao.CONSCIENTIZACAO);
        validarSoma(Transicao.CONVERSAO);
        validarSoma(Transicao.RETENCAO);
        validarSoma(Transicao.AGRAVAMENTO);
        validarSoma(Transicao.RECUPERACAO, Transicao.FALENCIA);
        for (Transicao t : Transicao.values()) {
            if (!Double.isFinite(t.pmax) || t.pmax < 0 || t.pmax > 1
                    || !Double.isFinite(t.k) || t.k <= 0 || !Double.isFinite(t.x0)) {
                throw new IllegalStateException("Parâmetro inválido: " + t);
            }
        }
    }

    private static void validarSoma(Transicao... transicoes) {
        double soma = 0;
        for (Transicao t : transicoes) soma += t.pmax;
        if (soma > 1.0 + 1e-12) {
            throw new IllegalStateException("Soma de Pmax excede 1");
        }
    }

    /** Gatilho inteiro ceil(70% de N), sem multiplicação long potencialmente excessiva. */
    public static long minimoExposicaoParaExpandir(long populacao) {
        if (populacao < 0) throw new IllegalArgumentException("População negativa");
        return (populacao / 10) * 7 + ((populacao % 10) * 7 + 9) / 10;
    }

    /** Mínimo inteiro de pessoas para atingir a condição de domínio. */
    public static long minimoFalenciaParaDominar(long populacao) {
        if (populacao < 0) throw new IllegalArgumentException("População negativa");
        return (populacao / 5) + ((populacao % 5) > 0 ? 1 : 0);
    }

    /** Quantidade da semente (1%), arredondamento determinístico. */
    public static long pessoasSemente(long populacao) {
        if (populacao < 0) throw new IllegalArgumentException("População negativa");
        return (populacao / 100) + ((populacao % 100) >= 50 ? 1 : 0);
    }
}

package com.ludopatia.game.engine;

import com.ludopatia.game.engine.CalculadoraBonusEstrategias.Bonus;
import com.ludopatia.game.engine.ConfiguracaoSimulacao.Transicao;
import com.ludopatia.game.infrastructure.model.entities.Pais;
import com.ludopatia.game.infrastructure.model.entities.PartidaPais;

/** Cálculos puros da v3: índices normalizados, logística e reação social. */
public final class CalculadoraProbabilidades {
    private CalculadoraProbabilidades() { }

    public static double reacaoNormalizada(PartidaPais estado, long total) {
        if (total <= 0) throw new IllegalArgumentException("População inválida");
        return 0.50 * (estado.getNumJogadoresEmRisco() / (double) total)
                + 0.30 * (estado.getNumExpostos() / (double) total)
                + 0.20 * (estado.getNumRecuperados() / (double) total);
    }

    public static double reacaoPercentual(PartidaPais estado, long total) {
        return 100.0 * reacaoNormalizada(estado, total);
    }

    public static Probabilidades calcular(Pais pais, PartidaPais estado, Bonus bonus) {
        double ac = pais.getAcessibilidade() / 100.0;
        double rc = pais.getReceptividade() / 100.0;
        double vn = pais.getVulnerabilidade() / 100.0;
        double rn = pais.getResistencia() / 100.0;
        double rRS = estado.getNumJogadoresEmRisco() / (double) pais.getPopulacaoTotal();
        double reacaoEfetiva = reacaoNormalizada(estado, pais.getPopulacaoTotal()) * bonus.fatorReacao();

        return new Probabilidades(
                transicao(Transicao.EXPOSICAO, (2 * ac + rc - rn) / 4, bonus.exposicao(), reacaoEfetiva),
                transicao(Transicao.CONSCIENTIZACAO, (rn + rRS) / 2, 0, reacaoEfetiva),
                transicao(Transicao.CONVERSAO, (ac + 2 * rc + vn - rn) / 5, bonus.conversao(), reacaoEfetiva),
                transicao(Transicao.RETENCAO, (2 * rc + vn - rn) / 4, bonus.retencao(), reacaoEfetiva),
                transicao(Transicao.AGRAVAMENTO, (rc + 2 * vn - rn) / 4, bonus.agravamento(), reacaoEfetiva),
                transicao(Transicao.RECUPERACAO, (rn - vn) / 2, 0, reacaoEfetiva),
                transicao(Transicao.FALENCIA, (vn - 2 * rn) / 3, 0, reacaoEfetiva)
        );
    }

    private static double transicao(Transicao t, double xBase, double bonus, double reacaoEfetiva) {
        double x0 = t.x0 + (Boolean.TRUE.equals(t.prejudicial)
                ? ConfiguracaoSimulacao.LAMBDA_REACAO * reacaoEfetiva
                : -ConfiguracaoSimulacao.MU_REACAO * reacaoEfetiva);
        return logistica(t, xBase + bonus, x0);
    }

    /** Implementação numericamente estável também para argumentos extremos. */
    public static double logistica(Transicao t, double x, double x0) {
        double z = t.k * (x - x0);
        double sigmoide;
        if (z >= 0) {
            sigmoide = 1.0 / (1.0 + Math.exp(-z));
        } else {
            double expZ = Math.exp(z);
            sigmoide = expZ / (1.0 + expZ);
        }
        return t.pmax * sigmoide;
    }

    public static double probabilidadeExpansao(Pais origem, Pais destino) {
        double be = origem.getBonusExpansaoPercentual() / 100.0;
        double ac = destino.getAcessibilidade() / 100.0;
        double rc = destino.getReceptividade() / 100.0;
        double rn = destino.getResistencia() / 100.0;
        double x = (2 * be + ac + rc - rn) / 5.0;
        return logistica(Transicao.EXPANSAO, x, Transicao.EXPANSAO.x0);
    }

    public record Probabilidades(double exposicao, double conscientizacao,
                                 double conversao, double retencao,
                                 double agravamento, double recuperacao,
                                 double falencia) { }
}

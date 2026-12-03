package com.ludopatia.game.engine;

import com.ludopatia.game.infrastructure.model.entities.Estrategia;
import com.ludopatia.game.infrastructure.model.entities.PartidaEstrategia;

import java.util.*;

/**
 * Política de bônus v3: participação da árvore adquirida. Os valores individuais
 * do EstrategiaSeeder NÃO são somados, para evitar dupla contagem. Permite
 * substituir a política quando os efeitos por nível forem balanceados.
 */
public final class CalculadoraBonusEstrategias {
    private final Map<Long, Long> tipoPorEstrategia = new HashMap<>();
    private final Map<Long, Integer> totalPorTipo = new HashMap<>();

    public CalculadoraBonusEstrategias(Collection<Estrategia> catalogo) {
        for (Estrategia estrategia : catalogo) {
            if (tipoPorEstrategia.put(estrategia.getId(), estrategia.getIdTipo()) != null) {
                throw new IllegalArgumentException("Estratégia duplicada no catálogo");
            }
            totalPorTipo.merge(estrategia.getIdTipo(), 1, Integer::sum);
        }
        for (long tipo : new long[]{1, 2, 3}) {
            if (!totalPorTipo.containsKey(tipo)) {
                throw new IllegalArgumentException("Árvore de estratégia ausente: " + tipo);
            }
        }
    }

    public Bonus calcular(Collection<PartidaEstrategia> adquiridas) {
        Map<Long, Integer> quantidade = new HashMap<>();
        Set<Long> ids = new HashSet<>();
        for (PartidaEstrategia adquirida : adquiridas) {
            if (!ids.add(adquirida.getIdEstrategia())) continue;
            Long tipo = tipoPorEstrategia.get(adquirida.getIdEstrategia());
            if (tipo == null) {
                throw new IllegalStateException("Estratégia adquirida não existe no catálogo: "
                        + adquirida.getIdEstrategia());
            }
            quantidade.merge(tipo, 1, Integer::sum);
        }
        double pub = fracao(quantidade, 1L);
        double plat = fracao(quantidade, 2L);
        double res = fracao(quantidade, 3L);
        return new Bonus(0.5 * pub,
                0.5 * Math.min(1, pub + plat),
                0.5 * plat,
                0.5 * plat,
                1 - ConfiguracaoSimulacao.REDUCAO_REACAO_RESISTENCIA * res);
    }

    private double fracao(Map<Long, Integer> quantidade, long tipo) {
        return Math.min(1.0, quantidade.getOrDefault(tipo, 0)
                / (double) totalPorTipo.get(tipo));
    }

    public record Bonus(double exposicao, double conversao, double retencao,
                        double agravamento, double fatorReacao) { }
}

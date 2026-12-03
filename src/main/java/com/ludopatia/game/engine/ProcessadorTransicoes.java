package com.ludopatia.game.engine;

import com.ludopatia.game.engine.CalculadoraProbabilidades.Probabilidades;
import com.ludopatia.game.infrastructure.model.entities.PartidaPais;

/** Fluxos simultâneos inteiros de um ciclo; arredondamento sem perda de pessoas. */
public final class ProcessadorTransicoes {
    private ProcessadorTransicoes() { }

    public static PartidaPais processar(PartidaPais antes, Probabilidades p, long total) {
        long po = antes.getNumNaoExpostos();
        long ex = antes.getNumExpostos();
        long jg = antes.getNumJogadores();
        long jr = antes.getNumJogadoresRecorrentes();
        long rs = antes.getNumJogadoresEmRisco();
        long rp = antes.getNumRecuperados();
        long fa = antes.getNumJogadoresEmFalencia();

        long[] saidasPO = alocar(po, p.exposicao(), p.conscientizacao());
        long novosExpostos = saidasPO[0];
        long novosConscientizados = saidasPO[1];
        long novosJogadores = alocar(ex, p.conversao())[0];
        long novosRecorrentes = alocar(jg, p.retencao())[0];
        long novosEmRisco = alocar(jr, p.agravamento())[0];
        long[] saidasRS = alocar(rs, p.recuperacao(), p.falencia());
        long novosRecuperados = saidasRS[0];
        long novosFalidos = saidasRS[1];

        long novoPO = Math.subtractExact(po, Math.addExact(novosExpostos, novosConscientizados));
        long novoEX = Math.subtractExact(Math.addExact(ex, novosExpostos), novosJogadores);
        long novoJG = Math.subtractExact(Math.addExact(jg, novosJogadores), novosRecorrentes);
        long novoJR = Math.subtractExact(Math.addExact(jr, novosRecorrentes), novosEmRisco);
        long novoRS = Math.subtractExact(Math.addExact(rs, novosEmRisco), Math.addExact(novosRecuperados, novosFalidos));
        long novoRP = Math.addExact(rp, Math.addExact(novosConscientizados, novosRecuperados));
        long novoFA = Math.addExact(fa, novosFalidos);
        long acumulado = Math.addExact(antes.getNumExpostosAcumulado(), novosExpostos);

        // Reação exibida corresponde ao estado DEPOIS do ciclo; seu uso matemático
        // nos fluxos acima corresponde ao estado ANTES, evitando dependência de ordem.
        PartidaPais intermediario = new PartidaPais(Math.toIntExact(antes.getIdPartida()), antes.getIdPais(),
                novoPO, novoEX, novoJG, novoJR, novoRS, novoFA, novoRP,
                acumulado, true, null);
        double reacao = CalculadoraProbabilidades.reacaoPercentual(intermediario, total);
        PartidaPais depois = new PartidaPais(Math.toIntExact(antes.getIdPartida()), antes.getIdPais(),
                novoPO, novoEX, novoJG, novoJR, novoRS, novoFA, novoRP,
                acumulado, true, reacao);
        validarTotal(depois, total);
        return depois;
    }

    /**
     * Alocação por maiores restos, com empate por ordem dos destinos.
     * Arredonda a SOMA das saídas e distribui unidades pelas maiores partes
     * fracionárias. Para fluxos únicos equivale a Math.round(população * P).
     */
    static long[] alocar(long origem, double... probabilidades) {
        if (origem < 0) throw new IllegalArgumentException("Origem negativa");
        long[] valores = new long[probabilidades.length];
        double[] restos = new double[probabilidades.length];
        double esperadoTotal = 0;
        long totalBase = 0;
        for (int i = 0; i < probabilidades.length; i++) {
            double probabilidade = probabilidades[i];
            if (!Double.isFinite(probabilidade) || probabilidade < 0 || probabilidade > 1) {
                throw new IllegalArgumentException("Probabilidade fora de [0,1]");
            }
            double esperado = origem * probabilidade;
            long base = (long) Math.floor(esperado);
            valores[i] = base;
            restos[i] = esperado - base;
            esperadoTotal += esperado;
            totalBase = Math.addExact(totalBase, base);
        }
        if (esperadoTotal > origem + 1e-7) {
            throw new IllegalArgumentException("Soma das probabilidades de saída excede 1");
        }
        long totalInteiro = Math.min(origem, Math.round(esperadoTotal));
        long faltantes = totalInteiro - totalBase;
        if (faltantes < 0 || faltantes > probabilidades.length) {
            throw new IllegalStateException("Arredondamento inconsistente");
        }
        for (long j = 0; j < faltantes; j++) {
            int melhor = -1;
            for (int i = 0; i < restos.length; i++) {
                if (melhor < 0 || restos[i] > restos[melhor]) melhor = i;
            }
            if (melhor < 0) throw new IllegalStateException("Sem destino para resto");
            valores[melhor]++;
            restos[melhor] = -1;
        }
        return valores;
    }

    public static void validarTotal(PartidaPais p, long total) {
        long soma = Math.addExact(p.getNumNaoExpostos(), p.getNumExpostos());
        soma = Math.addExact(soma, p.getNumJogadores());
        soma = Math.addExact(soma, p.getNumJogadoresRecorrentes());
        soma = Math.addExact(soma, p.getNumJogadoresEmRisco());
        soma = Math.addExact(soma, p.getNumRecuperados());
        soma = Math.addExact(soma, p.getNumJogadoresEmFalencia());
        if (soma != total || p.getNumExpostosAcumulado() > total) {
            throw new IllegalStateException("População ou exposição acumulada inconsistente no país "
                    + p.getIdPais() + ": " + soma + " != " + total);
        }
    }
}

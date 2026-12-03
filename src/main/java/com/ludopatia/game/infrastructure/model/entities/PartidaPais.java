
package com.ludopatia.game.infrastructure.model.entities;

public class PartidaPais {

    private final int idPartida;
    private final int idPais;

    private final long numNaoExpostos;
    private final long numExpostos;
    private final long numJogadores;
    private final long numJogadoresRecorrentes;
    private final long numJogadoresEmRisco;
    private final long numJogadoresEmFalencia;
    private final long numRecuperados;
    // Contador histórico (não é um compartimento populacional).
    private final long numExpostosAcumulado;
    private final boolean ativo;

    private final Double valorReacaoPais;

    public PartidaPais(
            int idPartida,
            int idPais,
            long numNaoExpostos,
            long numExpostos,
            long numJogadores,
            long numJogadoresRecorrentes,
            long numJogadoresEmRisco,
            long numJogadoresEmFalencia,
            long numRecuperados,
            long numExpostosAcumulado,
            boolean ativo,
            Double valorReacaoPais) {

        if (idPartida <= 0 || idPais <= 0) {
            throw new IllegalArgumentException(
                    "IDs da partida e do país devem ser positivos."
            );
        }

        if (numNaoExpostos < 0 ||
                numExpostos < 0 ||
                numJogadores < 0 ||
                numJogadoresRecorrentes < 0 ||
                numJogadoresEmRisco < 0 ||
                numJogadoresEmFalencia < 0 ||
                numRecuperados < 0) {

            throw new IllegalArgumentException(
                    "Os estados populacionais não podem ser negativos."
            );
        }

        if (numExpostosAcumulado < numExpostos || numExpostosAcumulado < 0) {
            throw new IllegalArgumentException("Exposição acumulada menor que EX atual.");
        }
        if (!ativo && numExpostosAcumulado > 0) {
            throw new IllegalArgumentException("País inativo não pode ter exposição acumulada.");
        }

        if (valorReacaoPais != null &&
                !Double.isFinite(valorReacaoPais)) {

            throw new IllegalArgumentException(
                    "O valor de reação do país deve ser finito."
            );
        }

        this.idPartida = idPartida;
        this.idPais = idPais;
        this.numNaoExpostos = numNaoExpostos;
        this.numExpostos = numExpostos;
        this.numJogadores = numJogadores;
        this.numJogadoresRecorrentes = numJogadoresRecorrentes;
        this.numJogadoresEmRisco = numJogadoresEmRisco;
        this.numJogadoresEmFalencia = numJogadoresEmFalencia;
        this.numRecuperados = numRecuperados;
        this.numExpostosAcumulado = numExpostosAcumulado;
        this.ativo = ativo;
        this.valorReacaoPais = valorReacaoPais;
    }

    /**
     * Construtor legado: preserva compatibilidade com testes e chamadas antigas.
     * Não é possível reconstruir exposição histórica a partir dos compartimentos.
     * Para simulação real, sempre utilizar o construtor completo.
     */
    @Deprecated
    public PartidaPais(int idPartida, int idPais, long numNaoExpostos,
                       long numExpostos, long numJogadores, long numJogadoresRecorrentes,
                       long numJogadoresEmRisco, long numJogadoresEmFalencia,
                       long numRecuperados, Double valorReacaoPais) {
        this(idPartida, idPais, numNaoExpostos, numExpostos, numJogadores,
                numJogadoresRecorrentes, numJogadoresEmRisco, numJogadoresEmFalencia,
                numRecuperados, numExpostos, numExpostos > 0, valorReacaoPais);
    }

    public long getIdPartida() {
        return idPartida;
    }

    public int getIdPais() {
        return idPais;
    }

    public long getNumNaoExpostos() {
        return numNaoExpostos;
    }

    public long getNumExpostos() {
        return numExpostos;
    }

    public long getNumJogadores() {
        return numJogadores;
    }

    public long getNumJogadoresRecorrentes() {
        return numJogadoresRecorrentes;
    }

    public long getNumJogadoresEmRisco() {
        return numJogadoresEmRisco;
    }

    public long getNumJogadoresEmFalencia() {
        return numJogadoresEmFalencia;
    }

    public long getNumRecuperados() {
        return numRecuperados;
    }

    public long getNumExpostosAcumulado() { return numExpostosAcumulado; }

    public boolean isAtivo() { return ativo; }

    public Double getValorReacaoPais() {
        return valorReacaoPais;
    }
}

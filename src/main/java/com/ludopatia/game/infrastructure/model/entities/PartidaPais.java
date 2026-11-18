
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
        this.valorReacaoPais = valorReacaoPais;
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

    public Double getValorReacaoPais() {
        return valorReacaoPais;
    }
}

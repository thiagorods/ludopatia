
package com.ludopatia.game.infrastructure.model.entities;

import java.util.Objects;

public class Partida {

    private final long id;
    private final int idPaisInicial;

    private final String nomeEmpresa;
    private final StatusPartida status;

    private final int ciclo;
    private final int valorInfluencia;

    public Partida(
            long id,
            int idPaisInicial,
            String nomeEmpresa,
            StatusPartida status,
            int ciclo,
            int valorInfluencia) {

        if (id < 0) {
            throw new IllegalArgumentException(
                    "ID da partida inválido."
            );
        }

        if (idPaisInicial <= 0) {
            throw new IllegalArgumentException(
                    "ID do país inválido."
            );
        }

        if (nomeEmpresa == null || nomeEmpresa.isBlank()) {
            throw new IllegalArgumentException(
                    "O nome da empresa não pode estar vazio."
            );
        }

        if (ciclo < 0) {
            throw new IllegalArgumentException(
                    "O ciclo não pode ser negativo."
            );
        }

        if (valorInfluencia < 0) {
            throw new IllegalArgumentException(
                    "A Influência não pode ser negativa."
            );
        }

        this.id = id;
        this.idPaisInicial = idPaisInicial;
        this.nomeEmpresa = nomeEmpresa;
        this.status = Objects.requireNonNull(status);
        this.ciclo = ciclo;
        this.valorInfluencia = valorInfluencia;
    }

    public long getId() {
        return id;
    }

    public int getIdPaisInicial() {
        return idPaisInicial;
    }

    public String getNomeEmpresa() {
        return nomeEmpresa;
    }

    public StatusPartida getStatus() {
        return status;
    }

    public int getCiclo() {
        return ciclo;
    }

    public int getValorInfluencia() {
        return valorInfluencia;
    }
}

package com.ludopatia.game.infrastructure.model.entities;

import java.util.Objects;

public class EstadoMarco {

    private final MarcoInfluencia marco;
    private final boolean conquistado;
    private final Integer cicloConquista;

    public EstadoMarco(
            MarcoInfluencia marco,
            boolean conquistado,
            Integer cicloConquista) {

        this.marco = Objects.requireNonNull(marco);

        if (conquistado && cicloConquista == null) {
            throw new IllegalArgumentException(
                    "Um marco conquistado precisa ter um ciclo."
            );
        }

        if (!conquistado && cicloConquista != null) {
            throw new IllegalArgumentException(
                    "Um marco não conquistado não pode ter ciclo."
            );
        }

        if (cicloConquista != null && cicloConquista < 0) {
            throw new IllegalArgumentException(
                    "O ciclo da conquista não pode ser negativo."
            );
        }

        this.conquistado = conquistado;
        this.cicloConquista = cicloConquista;
    }

    public MarcoInfluencia getMarco() {
        return marco;
    }

    public boolean isConquistado() {
        return conquistado;
    }

    public Integer getCicloConquista() {
        return cicloConquista;
    }
}
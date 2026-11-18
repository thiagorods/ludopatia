package com.ludopatia.game.infrastructure.model.entities;

import java.util.List;
import java.util.Objects;

public class EstadoPartida {

    private final Partida partida;
    private final List<PartidaPais> paises;
    private final List<PartidaEstrategia> estrategias;
    private final List<PartidaNoticia> noticias;
    private final List<EstadoMarco> marcosInfluencia;

    public EstadoPartida(
            Partida partida,
            List<PartidaPais> paises,
            List<PartidaEstrategia> estrategias,
            List<PartidaNoticia> noticias,
            List<EstadoMarco> marcosInfluencia) {

        this.partida = Objects.requireNonNull(partida);

        this.paises = List.copyOf(
                Objects.requireNonNull(paises)
        );

        this.estrategias = List.copyOf(
                Objects.requireNonNull(estrategias)
        );

        this.noticias = List.copyOf(
                Objects.requireNonNull(noticias)
        );

        this.marcosInfluencia = List.copyOf(
                Objects.requireNonNull(marcosInfluencia)
        );
    }

    public Partida getPartida() {
        return partida;
    }

    public List<PartidaPais> getPaises() {
        return paises;
    }

    public List<PartidaEstrategia> getEstrategias() {
        return estrategias;
    }

    public List<PartidaNoticia> getNoticias() {
        return noticias;
    }

    public List<EstadoMarco> getMarcosInfluencia() {
        return marcosInfluencia;
    }
}

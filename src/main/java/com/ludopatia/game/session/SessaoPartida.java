package com.ludopatia.game.session;

import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.Partida;

import java.util.Objects;
import java.util.Optional;

/**
 * Mantém os dados necessários para iniciar e acompanhar a sessão atual.
 *
 * PartidaConfig é a configuração anterior à criação no banco; Partida é a
 * representação persistida, disponível depois da escolha do país inicial.
 */
public final class SessaoPartida {

    private static volatile PartidaConfig config;
    private static volatile EstadoPartida estadoPartida;

    private SessaoPartida() { }

    public static void definir(PartidaConfig c) {
        config = Objects.requireNonNull(c);
        estadoPartida = null;
    }

    public static PartidaConfig obterPartidaConfig() {
        PartidaConfig c = config;
        if (c == null) {
            throw new IllegalStateException("Nenhuma partida configurada.");
        }
        return c;
    }

    public static EstadoPartida obterEstadoPartida() {
        return estadoPartida;
    }

    public static void definirEstadoPartidaAtual(EstadoPartida partida) {
        estadoPartida = Objects.requireNonNull(partida);
    }

    public static Optional<EstadoPartida> getEstadoPartidaAtual() {
        return Optional.ofNullable(estadoPartida);
    }

    public static void limpar() {
        config = null;
        estadoPartida = null;
    }
}

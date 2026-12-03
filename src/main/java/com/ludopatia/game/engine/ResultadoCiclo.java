package com.ludopatia.game.engine;

import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;

import java.util.List;
import java.util.Set;

/** Retorno imutável do processamento, desacoplado do JavaFX e do banco. */
public record ResultadoCiclo(EstadoPartida estadoAtualizado,
                             List<EventoExpansao> expansoes,
                             Set<Integer> paisesDominados) {
    public ResultadoCiclo {
        if (estadoAtualizado == null || expansoes == null || paisesDominados == null) {
            throw new IllegalArgumentException("Resultado do ciclo incompleto");
        }
        expansoes = List.copyOf(expansoes);
        paisesDominados = Set.copyOf(paisesDominados);
    }
}

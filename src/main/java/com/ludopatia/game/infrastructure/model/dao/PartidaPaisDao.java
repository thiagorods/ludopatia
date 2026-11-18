
package com.ludopatia.game.infrastructure.model.dao;

import com.ludopatia.game.infrastructure.model.entities.PartidaPais;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface PartidaPaisDao {

    // Adiciona um país a uma partida.
    void adicionar(PartidaPais partidaPais)
            throws SQLException;

    // Busca o estado de um país em uma partida.
    Optional<PartidaPais> buscarPorPartidaEPais(
            long idPartida,
            int idPais
    ) throws SQLException;

    // Lista todos os países registrados na partida.
    List<PartidaPais> listarPorPartida(long idPartida)
            throws SQLException;

    // Atualiza o estado populacional de um país.
    boolean atualizar(PartidaPais partidaPais)
            throws SQLException;
}

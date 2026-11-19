package com.ludopatia.game.service;

import com.ludopatia.game.infrastructure.database.ConnectionFactory;
import com.ludopatia.game.infrastructure.model.dao.impl.EstrategiaConexaoDaoJDBC;
import com.ludopatia.game.infrastructure.model.dao.impl.EstrategiaDaoJDBC;
import com.ludopatia.game.infrastructure.model.dao.impl.TipoEstrategiaDaoJDBC;
import com.ludopatia.game.infrastructure.model.entities.Estrategia;
import com.ludopatia.game.infrastructure.model.entities.EstrategiaConexao;
import com.ludopatia.game.infrastructure.model.entities.TipoEstrategia;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Consulta o catálogo de estratégias (as árvores). O que o jogador já comprou fica na partida. */
public class EstrategiaService {

    public List<TipoEstrategia> listarTipos() throws SQLException {
        try (Connection connection = ConnectionFactory.getConnection()) {
            return new TipoEstrategiaDaoJDBC(connection).listarTodos();
        }
    }

    public List<Estrategia> listarEstrategias() throws SQLException {
        try (Connection connection = ConnectionFactory.getConnection()) {
            return new EstrategiaDaoJDBC(connection).listarTodas();
        }
    }

    /** Cada conexão significa "a origem libera o destino" (pré-requisito). */
    public List<EstrategiaConexao> listarConexoes() throws SQLException {
        try (Connection connection = ConnectionFactory.getConnection()) {
            return new EstrategiaConexaoDaoJDBC(connection).listarTodas();
        }
    }
}

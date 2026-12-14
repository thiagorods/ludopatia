
package com.ludopatia.game.service;

import com.ludopatia.game.infrastructure.database.ConnectionFactory;
import com.ludopatia.game.infrastructure.model.dao.*;
import com.ludopatia.game.infrastructure.model.dao.impl.*;
import com.ludopatia.game.infrastructure.model.entities.*;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Coordena a criação, persistência e recuperação de partidas.
 * Operações que modificam várias tabelas usam uma transação.
 */
public class PartidaService {

    /**
     * Cria uma partida e inicializa seus países.
     * Também concede o marco inicial de Influência.
     *
     * @return o estado completo da partida recém-criada.
     */
    public EstadoPartida criarPartida(
            String nomeEmpresa,
            int idPaisInicial) throws SQLException {

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            connection.setAutoCommit(false);

            try {
                PaisDao paisDao = new PaisDaoJDBC(connection);

                // Confirma que o país escolhido existe.
                paisDao.buscarPorId(idPaisInicial)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "O país selecionado não existe."
                        ));

                // Consulta todos os países do catálogo.
                var paises = paisDao.listarTodos();

                if (paises.isEmpty()) {
                    throw new SQLException(
                            "Nenhum país foi cadastrado no banco."
                    );
                }

                RecursoDao recursoDao =
                        new RecursoDaoJDBC(connection);

                Recurso influencia = recursoDao
                        .buscarPorNome("Influência")
                        .orElseThrow(() -> new SQLException(
                                "O recurso Influência não está cadastrado."
                        ));

                // Cria os dados gerais da partida.
                Partida partidaNova = new Partida(
                        0L,
                        idPaisInicial,
                        nomeEmpresa,
                        StatusPartida.EM_ANDAMENTO,
                        0,
                        influencia.getValorInicial()
                );

                PartidaDao partidaDao =
                        new PartidaDaoJDBC(connection);

                int idPartida = partidaDao.criar(partidaNova);

                PartidaPaisDao partidaPaisDao =
                        new PartidaPaisDaoJDBC(connection);

                // Inicializa a população de TODOS os países.
                for (Pais pais : paises) {

                    int idPais = Math.toIntExact(pais.getId());

                    PartidaPais estadoInicial = new PartidaPais(
                            idPartida,
                            idPais,
                            pais.getPopulacaoTotal(),
                            0,
                            0,
                            0,
                            0,
                            0,
                            0,
                            0,       // exposição acumulada
                            false,   // país não ativado
                            null
                    );

                    partidaPaisDao.adicionar(estadoInicial);
                }

                // Apenas o país escolhido é considerado
                // inicial para a conquista do primeiro marco.
                MarcoInfluenciaService marcoService =
                        new MarcoInfluenciaService(connection);

                marcoService.avaliarEConceder(
                        idPartida,
                        0,
                        1
                );

                // Recupera o estado completo da partida,
                // incluindo o saldo atualizado pela recompensa.
                EstadoPartida estado = carregarEstadoPartida(
                        connection,
                        idPartida
                );

                // Confirma a criação e a inicialização completa.
                connection.commit();

                return estado;

            } catch (SQLException | RuntimeException e) {
                realizarRollback(connection, e);
                throw e;
            }
        }
    }

    /**
     * Salva o estado completo de uma partida existente.
     */
    public void salvarPartida(EstadoPartida estado)
            throws SQLException {
        salvarPartida(estado, false);
    }

    /** Salva um ciclo da simulação e sua eventual notícia na mesma transação. */
    public EstadoPartida salvarCiclo(EstadoPartida estado) throws SQLException {
        return salvarPartida(estado, true);
    }

    private EstadoPartida salvarPartida(EstadoPartida estado, boolean gerarNoticia)
            throws SQLException {
        Objects.requireNonNull(
                estado,
                "O estado da partida é obrigatório."
        );

        Partida partida = Objects.requireNonNull(
                estado.getPartida(),
                "A partida associada ao estado é obrigatória."
        );

        long idPartida = partida.getId();

        if (idPartida <= 0) {
            throw new IllegalArgumentException(
                    "A partida precisa estar cadastrada antes de ser salva."
            );
        }

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            connection.setAutoCommit(false);

            try {
                PartidaDao partidaDao =
                        new PartidaDaoJDBC(connection);

                PartidaPaisDao partidaPaisDao =
                        new PartidaPaisDaoJDBC(connection);

                PartidaEstrategiaDao estrategiaDao =
                        new PartidaEstrategiaDaoJDBC(connection);

                PartidaNoticiaDao noticiaDao =
                        new PartidaNoticiaDaoJDBC(connection);

                PartidaMarcoDao marcoDao =
                        new PartidaMarcoDaoJDBC(connection);

                // 1. Verifica a existência da partida.
                Partida salva = partidaDao.buscarPorId(idPartida)
                        .orElseThrow(() -> new SQLException(
                                "Partida não encontrada: " + idPartida
                        ));

                if (salva.getIdPaisInicial()
                        != partida.getIdPaisInicial()) {

                    throw new IllegalArgumentException(
                            "Não é permitido alterar o país inicial."
                    );
                }

                if (partida.getCiclo() < salva.getCiclo()) {
                    throw new IllegalArgumentException(
                            "Não é permitido salvar um ciclo anterior."
                    );
                }

                // 2. Salva os dados gerais da partida.
                boolean atualizada = partidaDao.atualizar(partida);

                if (!atualizada) {
                    throw new SQLException(
                            "Não foi possível atualizar a partida."
                    );
                }

                // 3. Insere ou atualiza os países da partida.
                for (PartidaPais pais : estado.getPaises()) {

                    validarPartida(
                            idPartida,
                            pais.getIdPartida(),
                            "País"
                    );

                    boolean existe = partidaPaisDao
                            .buscarPorPartidaEPais(
                                    idPartida,
                                    pais.getIdPais()
                            )
                            .isPresent();

                    if (existe) {
                        if (!partidaPaisDao.atualizar(pais)) {
                            throw new SQLException(
                                    "Falha ao atualizar o país: "
                                            + pais.getIdPais()
                            );
                        }
                    } else {
                        partidaPaisDao.adicionar(pais);
                    }
                }

                // 4. Registra estratégias ainda não salvas.
                for (PartidaEstrategia estrategia :
                        estado.getEstrategias()) {

                    validarPartida(
                            idPartida,
                            estrategia.getIdPartida(),
                            "Estratégia"
                    );

                    if (!estrategiaDao.existe(
                            idPartida,
                            estrategia.getIdEstrategia())) {

                        estrategiaDao.adicionar(estrategia);
                    }
                }

                // 5. Consulta o histórico de notícias existente.
                Set<ChaveNoticia> noticiasExistentes =
                        new HashSet<>();

                for (PartidaNoticia noticia :
                        noticiaDao.listarPorPartida(idPartida)) {

                    noticiasExistentes.add(new ChaveNoticia(
                            noticia.getIdNoticia(),
                            noticia.getCicloGerado()
                    ));
                }

                // 6. Registra apenas novas ocorrências de notícias.
                for (PartidaNoticia noticia :
                        estado.getNoticias()) {

                    validarPartida(
                            idPartida,
                            noticia.getIdPartida(),
                            "Notícia"
                    );

                    ChaveNoticia chave = new ChaveNoticia(
                            noticia.getIdNoticia(),
                            noticia.getCicloGerado()
                    );

                    if (noticiasExistentes.add(chave)) {
                        noticiaDao.registrar(noticia);
                    }
                }

                // 7. Persiste os marcos conquistados.
                for (EstadoMarco estadoMarco :
                        estado.getMarcosInfluencia()) {

                    if (!estadoMarco.isConquistado()) {
                        continue;
                    }

                    PartidaMarco conquista = new PartidaMarco(
                            idPartida,
                            estadoMarco.getMarco().getId(),
                            estadoMarco.getCicloConquista()
                    );

                    // O DAO evita registros duplicados.
                    marcoDao.registrar(conquista);
                }

                // 8. Avalia marcos após salvar os novos países e estratégias.
                // A recompensa de Influência é transacional com o estado.
                // Quem chamou salvarPartida deve recarregar o estado após o
                // commit caso precise das recompensas recém-concedidas.
                new MarcoInfluenciaService(connection).avaliarEConceder(
                        idPartida, partida.getCiclo(),
                        Math.toIntExact(estado.getNumPaisesAtivos()));

                // 9. Notícias da simulação são persistidas junto ao ciclo.
                if (gerarNoticia) {
                    new NoticiaService().gerarSeNecessario(connection, estado);
                }

                // Recarrega antes do commit para publicar o saldo e o histórico corretos.
                EstadoPartida persistido = gerarNoticia
                        ? carregarEstadoPartida(connection, idPartida) : estado;

                // 10. Confirma o salvamento completo.
                connection.commit();
                return persistido;

            } catch (SQLException | RuntimeException e) {
                realizarRollback(connection, e);
                throw e;
            }
        }
    }

    /**
     * Recupera uma partida existente e reconstrói seu estado completo.
     */
    public EstadoPartida recuperarPartida(long idPartida)
            throws SQLException {

        if (idPartida <= 0) {
            throw new IllegalArgumentException(
                    "ID da partida inválido."
            );
        }

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            connection.setAutoCommit(false);

            try {
                // Utiliza o método auxiliar para montar o estado.
                EstadoPartida estado = carregarEstadoPartida(
                        connection,
                        idPartida
                );

                connection.commit();

                return estado;

            } catch (SQLException | RuntimeException e) {
                realizarRollback(connection, e);
                throw e;
            }
        }
    }

    /**
     * Carrega todos os componentes de uma partida a partir do banco.
     *
     * Utiliza a conexão recebida, permitindo que seja chamado
     * dentro de uma transação já iniciada por outro método.
     *
     * Não abre, fecha, confirma ou desfaz a transação.
     */
    EstadoPartida carregarEstadoPartida(
            Connection connection,
            long idPartida) throws SQLException {

        PartidaDao partidaDao =
                new PartidaDaoJDBC(connection);

        PartidaPaisDao partidaPaisDao =
                new PartidaPaisDaoJDBC(connection);

        PartidaEstrategiaDao estrategiaDao =
                new PartidaEstrategiaDaoJDBC(connection);

        PartidaNoticiaDao noticiaDao =
                new PartidaNoticiaDaoJDBC(connection);

        MarcoInfluenciaDao marcoDao =
                new MarcoInfluenciaDaoJDBC(connection);

        // Recupera os dados gerais da partida.
        Partida partida = partidaDao
                .buscarPorId(idPartida)
                .orElseThrow(() -> new SQLException(
                        "Partida não encontrada: " + idPartida
                ));

        // Recupera todos os componentes associados à partida.
        return new EstadoPartida(
                partida,
                partidaPaisDao.listarPorPartida(idPartida),
                estrategiaDao.listarPorPartida(idPartida),
                noticiaDao.listarPorPartida(idPartida),
                marcoDao.listarEstadosPorPartida(idPartida)
        );
    }

    /**
     * Verifica se uma entidade pertence à partida informada.
     */
    private void validarPartida(
            long idEsperado,
            long idRecebido,
            String entidade) {

        if (idEsperado != idRecebido) {
            throw new IllegalArgumentException(
                    entidade + " pertence a outra partida."
            );
        }
    }

    /**
     * Executa rollback preservando o erro original.
     */
    private void realizarRollback(
            Connection connection,
            Exception erroOriginal) {

        try {
            connection.rollback();

        } catch (SQLException erroRollback) {
            erroOriginal.addSuppressed(erroRollback);
        }
    }

    /**
     * Identifica uma notícia em um ciclo específico.
     */
    private record ChaveNoticia(
            long idNoticia,
            int cicloGerado) {
    }
}

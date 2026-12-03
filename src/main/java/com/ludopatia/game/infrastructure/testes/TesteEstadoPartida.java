
package com.ludopatia.game.infrastructure.testes;

import com.ludopatia.game.infrastructure.database.ConnectionFactory;
import com.ludopatia.game.infrastructure.database.DatabaseInitializer;

import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.Partida;
import com.ludopatia.game.infrastructure.model.entities.PartidaPais;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;

import com.ludopatia.game.service.PartidaService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TesteEstadoPartida {

    public static void main(String[] args) {

        int idPartida = 0;

        // Valores utilizados na simulação.
        final long PESSOAS_MOVIMENTADAS = 1000;
        final long NOVOS_EXPOSTOS = 975;
        final long NOVOS_FALIDOS = 25;

        try {
            DatabaseInitializer.inicializar();

            PartidaService service = new PartidaService();

            // 1. Cria uma partida temporária no Brasil.
            EstadoPartida estadoPartidaCriada = service.criarPartida(
                    "Empresa Teste Salvamento",
                    1
            );

            idPartida = Math.toIntExact(estadoPartidaCriada.getPartida().getId());

            System.out.println(
                    "Partida criada! ID: " + idPartida
            );

            // 2. Recupera o estado inicial da partida.
            EstadoPartida inicial =
                    service.recuperarPartida(idPartida);

            Partida partida = inicial.getPartida();

            if (inicial.getPaises().size() != 10) {
                throw new IllegalStateException(
                        "A partida deveria iniciar com 10 países."
                );
            }

            // 3. Localiza o país inicial.
            PartidaPais paisInicial = inicial.getPaises()
                    .stream()
                    .filter(pais ->
                            pais.getIdPais() == partida.getIdPaisInicial()
                    )
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "O país inicial não foi encontrado."
                    ));

            long populacaoInicial =
                    paisInicial.getNumNaoExpostos();

            long falidosInicial =
                    paisInicial.getNumJogadoresEmFalencia();

            if (populacaoInicial < PESSOAS_MOVIMENTADAS) {
                throw new IllegalStateException(
                        "População insuficiente para o teste."
                );
            }

            if (NOVOS_EXPOSTOS + NOVOS_FALIDOS
                    != PESSOAS_MOVIMENTADAS) {
                throw new IllegalStateException(
                        "A distribuição populacional está incorreta."
                );
            }

            System.out.println(
                    "População inicial: " + populacaoInicial
            );

            System.out.println(
                    "Países inicializados: "
                            + inicial.getPaises().size()
            );

            System.out.println(
                    "Jogadores em falência inicialmente: "
                            + falidosInicial
            );

            // 4. Copia os estados dos 10 países.
            List<PartidaPais> paisesAtualizados =
                    new ArrayList<>(inicial.getPaises());

            // Simulação:
            // 1000 pessoas saem do grupo não exposto.
            // 975 ficam no grupo exposto.
            // 25 ficam no grupo de jogadores em falência.
            //
            // Este é apenas um cenário fictício para testar
            // o salvamento do novo atributo.

            PartidaPais estadoPaisAtualizado = new PartidaPais(
                    idPartida,
                    paisInicial.getIdPais(),

                    // Não expostos.
                    populacaoInicial - PESSOAS_MOVIMENTADAS,

                    // Expostos.
                    paisInicial.getNumExpostos() + NOVOS_EXPOSTOS,

                    // Jogadores.
                    paisInicial.getNumJogadores(),

                    // Jogadores recorrentes.
                    paisInicial.getNumJogadoresRecorrentes(),

                    // Jogadores em risco.
                    paisInicial.getNumJogadoresEmRisco(),

                    // NOVO: jogadores em falência.
                    falidosInicial + NOVOS_FALIDOS,

                    // Recuperados.
                    paisInicial.getNumRecuperados(),

                    // Exposição histórica (somente 975 entraram em EX).
                    paisInicial.getNumExpostosAcumulado() + NOVOS_EXPOSTOS,

                    // O país foi ativado.
                    true,

                    // Reação do país.
                    paisInicial.getValorReacaoPais()
            );

            // Substitui somente o Brasil.
            paisesAtualizados.replaceAll(pais ->
                    pais.getIdPais() == paisInicial.getIdPais()
                            ? estadoPaisAtualizado
                            : pais
            );

            // 5. Avança a partida para o ciclo 1.
            Partida partidaAtualizada = new Partida(
                    partida.getId(),
                    partida.getIdPaisInicial(),
                    partida.getNomeEmpresa(),
                    partida.getStatus(),
                    1,
                    partida.getValorInfluencia()
            );

            // 6. Monta o estado completo.
            EstadoPartida novoEstado = new EstadoPartida(
                    partidaAtualizada,
                    paisesAtualizados,
                    inicial.getEstrategias(),
                    inicial.getNoticias(),
                    inicial.getMarcosInfluencia()
            );

            // 7. Salva duas vezes para testar a persistência.
            service.salvarPartida(novoEstado);
            service.salvarPartida(novoEstado);

            // 8. Recupera o estado do SQLite.
            EstadoPartida recuperado =
                    service.recuperarPartida(idPartida);

            System.out.println("-----------------------------");

            System.out.println(
                    "Empresa: "
                            + recuperado.getPartida().getNomeEmpresa()
            );

            System.out.println(
                    "Ciclo: "
                            + recuperado.getPartida().getCiclo()
            );

            System.out.println(
                    "Influência: "
                            + recuperado.getPartida().getValorInfluencia()
            );

            System.out.println(
                    "Países registrados: "
                            + recuperado.getPaises().size()
            );

            System.out.println(
                    "Estratégias: "
                            + recuperado.getEstrategias().size()
            );

            System.out.println(
                    "Notícias: "
                            + recuperado.getNoticias().size()
            );

            System.out.println(
                    "Marcos disponíveis: "
                            + recuperado.getMarcosInfluencia().size()
            );

            if (recuperado.getPaises().size() != 10) {
                throw new IllegalStateException(
                        "A recuperação deveria retornar 10 países."
                );
            }

            // 9. Recupera o estado populacional do Brasil.
            PartidaPais paisRecuperado = recuperado.getPaises()
                    .stream()
                    .filter(pais ->
                            pais.getIdPais()
                                    == recuperado.getPartida()
                                    .getIdPaisInicial()
                    )
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "O país inicial não foi recuperado."
                    ));

            System.out.println("-----------------------------");
            System.out.println("ESTADOS POPULACIONAIS DO BRASIL");
            System.out.println("-----------------------------");

            System.out.println(
                    "Não expostos: "
                            + paisRecuperado.getNumNaoExpostos()
            );

            System.out.println(
                    "Expostos: "
                            + paisRecuperado.getNumExpostos()
            );

            System.out.println(
                    "Jogadores: "
                            + paisRecuperado.getNumJogadores()
            );

            System.out.println(
                    "Jogadores recorrentes: "
                            + paisRecuperado.getNumJogadoresRecorrentes()
            );

            System.out.println(
                    "Jogadores em risco: "
                            + paisRecuperado.getNumJogadoresEmRisco()
            );

            // NOVO: mostra o atributo recuperado do banco.
            System.out.println(
                    "Jogadores em falência: "
                            + paisRecuperado.getNumJogadoresEmFalencia()
            );

            System.out.println(
                    "Recuperados: "
                            + paisRecuperado.getNumRecuperados()
            );

            // 10. Valida todos os valores modificados.
            if (recuperado.getPartida().getCiclo() != 1 ||
                    recuperado.getMarcosInfluencia().size() != 12 ||
                    recuperado.getPartida().getValorInfluencia()
                            != partidaAtualizada.getValorInfluencia() ||
                    paisRecuperado.getNumNaoExpostos()
                            != populacaoInicial - PESSOAS_MOVIMENTADAS ||
                    paisRecuperado.getNumExpostos()
                            != paisInicial.getNumExpostos() + NOVOS_EXPOSTOS ||
                    paisRecuperado.getNumJogadoresEmFalencia()
                            != falidosInicial + NOVOS_FALIDOS ||
                    paisRecuperado.getNumExpostosAcumulado()
                            != paisInicial.getNumExpostosAcumulado() + NOVOS_EXPOSTOS ||
                    !paisRecuperado.isAtivo()) {

                throw new IllegalStateException(
                        "Falha ao salvar ou recuperar a partida."
                );
            }

            // 11. Verifica se os outros nove países não mudaram.
            for (PartidaPais paisOriginal : inicial.getPaises()) {

                if (paisOriginal.getIdPais()
                        == paisInicial.getIdPais()) {
                    continue;
                }

                PartidaPais paisSalvo = recuperado.getPaises()
                        .stream()
                        .filter(p ->
                                p.getIdPais() == paisOriginal.getIdPais()
                        )
                        .findFirst()
                        .orElseThrow();

                if (paisSalvo.getNumNaoExpostos()
                        != paisOriginal.getNumNaoExpostos() ||
                        paisSalvo.getNumJogadoresEmFalencia()
                                != paisOriginal.getNumJogadoresEmFalencia()) {

                    throw new IllegalStateException(
                            "Outro país foi alterado incorretamente."
                    );
                }
            }

            System.out.println("-----------------------------");
            System.out.println(
                    "Salvamento e recuperação funcionando!"
            );

            System.out.println(
                    "Persistência dos jogadores em falência: OK!"
            );

            // 12. Testa o status da partida EM_FALENCIA.
            Partida partidaEmFalencia = new Partida(
                    recuperado.getPartida().getId(),
                    recuperado.getPartida().getIdPaisInicial(),
                    recuperado.getPartida().getNomeEmpresa(),
                    StatusPartida.EM_FALENCIA,
                    recuperado.getPartida().getCiclo(),
                    recuperado.getPartida().getValorInfluencia()
            );

            EstadoPartida estadoFalencia = new EstadoPartida(
                    partidaEmFalencia,
                    recuperado.getPaises(),
                    recuperado.getEstrategias(),
                    recuperado.getNoticias(),
                    recuperado.getMarcosInfluencia()
            );

            service.salvarPartida(estadoFalencia);

            EstadoPartida recuperadoFalencia =
                    service.recuperarPartida(idPartida);

            if (recuperadoFalencia.getPartida().getStatus()
                    != StatusPartida.EM_FALENCIA) {

                throw new IllegalStateException(
                        "Falha ao salvar o status EM_FALENCIA."
                );
            }

            // Confere se o novo estado populacional
            // continua salvo mesmo após mudar o status.
            PartidaPais paisAposFalencia =
                    recuperadoFalencia.getPaises()
                            .stream()
                            .filter(p ->
                                    p.getIdPais()
                                            == partida.getIdPaisInicial()
                            )
                            .findFirst()
                            .orElseThrow();

            if (paisAposFalencia.getNumJogadoresEmFalencia()
                    != falidosInicial + NOVOS_FALIDOS) {

                throw new IllegalStateException(
                        "A quantidade de jogadores em falência "
                                + "foi alterada inesperadamente."
                );
            }

            System.out.println(
                    "Status recuperado: "
                            + recuperadoFalencia.getPartida().getStatus()
            );

            System.out.println(
                    "Jogadores em falência após salvar status: "
                            + paisAposFalencia.getNumJogadoresEmFalencia()
            );

            System.out.println("-----------------------------");
            System.out.println(
                    "Teste de EstadoPartida concluído com sucesso!"
            );

        } catch (SQLException | RuntimeException e) {

            System.err.println(
                    "Erro no teste de EstadoPartida:"
            );

            e.printStackTrace();

        } finally {

            // Remove apenas a partida temporária.
            if (idPartida > 0) {
                try {
                    removerPartidaTeste(idPartida);

                } catch (SQLException e) {

                    System.err.println(
                            "Não foi possível limpar a partida de teste."
                    );

                    e.printStackTrace();
                }
            }
        }
    }

    private static void removerPartidaTeste(long idPartida)
            throws SQLException {

        try (Connection connection =
                     ConnectionFactory.getConnection()) {

            connection.setAutoCommit(false);

            try {
                List<String> tabelas = List.of(
                        "partida_marco",
                        "partida_noticias",
                        "partida_estrategia",
                        "partida_pais",
                        "partida"
                );

                for (String tabela : tabelas) {

                    String sql = "DELETE FROM " + tabela
                            + " WHERE id_partida = ?";

                    try (PreparedStatement statement =
                                 connection.prepareStatement(sql)) {

                        statement.setLong(1, idPartida);
                        statement.executeUpdate();
                    }
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException erroRollback) {
                    e.addSuppressed(erroRollback);
                }

                throw e;
            }
        }
    }
}

package com.ludopatia.game.service;

import com.ludopatia.game.infrastructure.database.ConnectionFactory;
import com.ludopatia.game.infrastructure.model.dao.impl.NoticiaDaoJDBC;
import com.ludopatia.game.infrastructure.model.dao.impl.PartidaNoticiaDaoJDBC;
import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.Noticia;
import com.ludopatia.game.infrastructure.model.entities.PartidaNoticia;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

/** Notícias fictícias da simulação, sem alterar as probabilidades ou o saldo. */
public class NoticiaService {

    private static final int INTERVALO_CICLOS = 5;
    private final Random aleatorio = new Random();

    // Cada opção é uma manchete de caráter educativo, não uma notícia real.
    private static final List<Noticia> CATALOGO = List.of(
            modelo("INICIAL", "Começa a simulação", "O painel acompanhará os efeitos sociais ao longo dos ciclos."),
            modelo("INICIAL", "Observatório inicia acompanhamento", "Os indicadores fictícios serão atualizados durante a partida."),
            modelo("INICIAL", "Nova rodada de acompanhamento social", "O cenário inicial foi registrado para comparação com os próximos ciclos."),
            modelo("EVENTO", "Pesquisadores acompanham indicadores", "Os dados simulados ajudam a observar mudanças na população."),
            modelo("EVENTO", "Debate sobre publicidade digital", "Especialistas discutem transparência e proteção do público."),
            modelo("EVENTO", "Educação financeira em pauta", "A comunidade debate planejamento financeiro e escolhas informadas."),
            modelo("EVENTO", "Observatório divulga novo boletim", "O acompanhamento das consequências sociais continua."),
            modelo("EVENTO", "Proteção de consumidores em discussão", "Entidades discutem informação clara e direitos dos usuários."),
            modelo("EVENTO", "Famílias discutem prevenção de danos", "A conversa aberta e o apoio são temas do boletim fictício."),
            modelo("EVENTO", "Transparência digital ganha destaque", "O boletim aborda o papel da informação na proteção do público."),
            modelo("EVENTO", "Estudo acompanha mudanças no mapa", "Indicadores da simulação são monitorados ao longo do tempo."),
            modelo("CRITICA", "Indicadores de risco exigem atenção", "Há personagens em situação de risco na simulação."),
            modelo("CRITICA", "Apoio a pessoas em risco ganha destaque", "O cenário inclui personagens que precisam de acompanhamento."),
            modelo("CRITICA", "Prevenção de danos torna-se prioridade", "O boletim destaca a importância de reconhecer situações de risco."),
            modelo("FALENCIA", "Danos financeiros aparecem no cenário", "A simulação registra personagens em falência."),
            modelo("FALENCIA", "Atenção às consequências financeiras", "O painel registra perdas financeiras graves entre personagens."),
            modelo("FALENCIA", "Rede de apoio discute recuperação financeira", "Há personagens em falência; apoio e orientação são importantes."),
            modelo("RECUPERACAO", "Recuperação aparece nos indicadores", "O cenário inclui personagens recuperados."),
            modelo("RECUPERACAO", "Acompanhamento da recuperação continua", "O boletim acompanha os personagens que chegaram ao estado recuperado."),
            modelo("ENCERRAMENTO", "Simulação encerrada", "O histórico permanece disponível para analisar os efeitos sociais."),
            modelo("ENCERRAMENTO", "Balanço final do cenário", "Os indicadores finais permitem refletir sobre o impacto das apostas."),
            modelo("ENCERRAMENTO", "Observatório conclui o acompanhamento", "Os resultados são fictícios e não representam previsões reais.")
    );

    private static Noticia modelo(String tipo, String titulo, String descricao) {
        return new Noticia(0, titulo, descricao, tipo);
    }

    /** Deve ser chamado dentro da mesma transação que salva o ciclo. */
    public void gerarSeNecessario(Connection connection, EstadoPartida estado)
            throws SQLException {
        if (connection.getAutoCommit()) {
            throw new IllegalStateException("A notícia deve ser salva dentro da transação do ciclo.");
        }
        long idPartida = estado.getPartida().getId();
        int ciclo = estado.getPartida().getCiclo();
        if (estado.getPartida().getStatus() == StatusPartida.PAUSADO) return;
        var historicoDao = new PartidaNoticiaDaoJDBC(connection);
        List<PartidaNoticia> historico = historicoDao.listarPorPartida(idPartida);
        int ultimoCiclo = historico.isEmpty() ? -1 : historico.get(historico.size() - 1).getCicloGerado();
        boolean encerrada = estado.getPartida().getStatus() == StatusPartida.VITORIA
                || estado.getPartida().getStatus() == StatusPartida.DERROTA
                || estado.getPartida().getStatus() == StatusPartida.EM_FALENCIA;
        if (ultimoCiclo >= ciclo || (!historico.isEmpty() && !encerrada
                && ciclo - ultimoCiclo < INTERVALO_CICLOS)) return;

        var noticiaDao = new NoticiaDaoJDBC(connection);
        List<Noticia> cadastradas = noticiaDao.listarTodas();
        Map<Long, Noticia> porId = new HashMap<>();
        for (Noticia n : cadastradas) porId.put(n.getId(), n);
        Set<String> usadas = new HashSet<>();
        Set<String> recentes = new HashSet<>();
        for (int i = 0; i < historico.size(); i++) {
            Noticia n = porId.get(historico.get(i).getIdNoticia());
            if (n != null) {
                usadas.add(n.getTitulo());
                if (i >= historico.size() - 3) recentes.add(n.getTitulo());
            }
        }
        List<Noticia> opcoes = new ArrayList<>();
        for (Noticia n : CATALOGO) {
            if (elegivel(n.getTipo(), estado, encerrada)) opcoes.add(n);
        }
        // Evita repetição enquanto houver alternativas inéditas; depois, evita as três últimas.
        List<Noticia> novas = opcoes.stream().filter(n -> !usadas.contains(n.getTitulo())).toList();
        List<Noticia> naoRecentes = opcoes.stream().filter(n -> !recentes.contains(n.getTitulo())).toList();
        if (!novas.isEmpty()) opcoes = novas;
        else if (!naoRecentes.isEmpty()) opcoes = naoRecentes;
        Noticia escolhida = opcoes.get(aleatorio.nextInt(opcoes.size()));
        long idNoticia = 0;
        for (Noticia n : cadastradas) {
            if (n.getTitulo().equals(escolhida.getTitulo()) && n.getTipo().equals(escolhida.getTipo())
                    && n.getDescricao().equals(escolhida.getDescricao())) {
                idNoticia = n.getId();
                break;
            }
        }
        if (idNoticia == 0) idNoticia = noticiaDao.criar(escolhida);
        historicoDao.registrar(new PartidaNoticia(idPartida, idNoticia, ciclo));
    }

    private boolean elegivel(String tipo, EstadoPartida estado, boolean encerrada) {
        if (encerrada) return tipo.equals("ENCERRAMENTO");
        if (estado.getPartida().getCiclo() == 0) return tipo.equals("INICIAL");
        return switch (tipo) {
            case "EVENTO" -> true;
            case "CRITICA" -> estado.getNumJogadoresEmRisco() > 0;
            case "FALENCIA" -> estado.getNumJogadoresEmFalencia() > 0;
            case "RECUPERACAO" -> estado.getNumRecuperados() > 0;
            default -> false;
        };
    }

    /** Retorna até três manchetes recentes, da mais nova para a mais antiga. */
    public List<NoticiaExibida> listarRecentes(EstadoPartida estado) throws SQLException {
        List<NoticiaExibida> resultado = new ArrayList<>();
        List<PartidaNoticia> historico = estado.getNoticias();
        if (historico.isEmpty()) return resultado;
        try (Connection connection = ConnectionFactory.getConnection()) {
            var dao = new NoticiaDaoJDBC(connection);
            for (int i = historico.size() - 1; i >= 0 && resultado.size() < 3; i--) {
                PartidaNoticia registro = historico.get(i);
                Noticia noticia = dao.buscarPorId(registro.getIdNoticia())
                        .orElseThrow(() -> new SQLException("Notícia do histórico não encontrada."));
                resultado.add(new NoticiaExibida(noticia, registro.getCicloGerado()));
            }
        }
        return resultado;
    }

    public record NoticiaExibida(Noticia noticia, int ciclo) { }
}

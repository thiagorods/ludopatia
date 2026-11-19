package com.ludopatia.game.controller;

import com.ludopatia.game.infrastructure.model.entities.Estrategia;
import com.ludopatia.game.infrastructure.model.entities.EstrategiaConexao;
import com.ludopatia.game.infrastructure.model.entities.PartidaEstrategia;
import com.ludopatia.game.infrastructure.model.entities.TipoEstrategia;
import com.ludopatia.game.service.EstrategiaService;
import com.ludopatia.game.session.SessaoPartida;
import com.ludopatia.game.utils.EstiloUtil;
import com.ludopatia.game.view.strategies.LayoutArvore;
import com.ludopatia.game.view.strategies.LayoutArvore.Aresta;
import com.ludopatia.game.view.strategies.LayoutArvore.Posicao;
import com.ludopatia.game.view.strategies.NoEstrategia;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;

import java.net.URL;
import java.sql.SQLException;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Controller da tela de estratégias (strategies-view.fxml): uma aba por tipo de estratégia e, abaixo,
 * a árvore daquele tipo, montada a partir do banco (estrategia + estrategia_conexao).
 *
 * Cada árvore é desenhada uma vez e guardada; trocar de aba só alterna qual está visível.
 * O estado dos nós (adquirida, disponível, bloqueada) é recalculado em {@link #atualizarEstados()}.
 */
public class StrategiesViewController {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final String CAMINHO_ICONES = "/com/ludopatia/game/assets/images/strategies/";
    private static final Map<Long, String> GLIFOS_PADRAO = Map.of(1L, "♥", 2L, "♦", 3L, "♣");

    // Medidas lógicas da árvore, em pixels. O conjunto é reduzido ou ampliado (até ESCALA_MAXIMA) para caber na tela.
    private static final double LARGURA_NO = 124;
    private static final double ALTURA_NO = 84;
    private static final double ESPACO_X = 330;
    private static final double PASSO_Y = 100;
    private static final double MARGEM_ARVORE = 20;
    private static final double ESCALA_MAXIMA = 1.15;

    @FXML private HBox strategyTabs;
    @FXML private StackPane treeViewport;

    private final EstrategiaService service = new EstrategiaService();
    private final ToggleGroup abas = new ToggleGroup();
    private final Group areaDaArvore = new Group();     // o Group faz o StackPane centralizar o conteúdo já escalado

    private final Map<Long, Estrategia> estrategiasPorId = new HashMap<>();
    private final Map<Long, List<Estrategia>> estrategiasPorTipo = new HashMap<>();
    private final Map<Long, Set<Long>> prerequisitos = new HashMap<>();     // idDestino -> idsOrigem
    private final List<Aresta> arestas = new ArrayList<>();

    private final Map<Long, ArvoreDesenhada> arvores = new HashMap<>();
    private ArvoreDesenhada arvoreAtual;
    private Consumer<Estrategia> aoSelecionar = e -> { };

    private static final class ArvoreDesenhada {
        Pane canvas;
        double largura;
        double altura;
        final Map<Long, NoEstrategia> nos = new HashMap<>();
        final List<Ligacao> ligacoes = new ArrayList<>();
    }

    private record Ligacao(long origem, long destino, Path caminho) { }

    @FXML
    private void initialize() {
        List<TipoEstrategia> tipos;
        try {
            tipos = service.listarTipos();
            for (Estrategia e : service.listarEstrategias()) {
                estrategiasPorId.put(e.getId(), e);
                estrategiasPorTipo.computeIfAbsent(e.getIdTipo(), k -> new ArrayList<>()).add(e);
            }
            for (EstrategiaConexao c : service.listarConexoes()) {
                arestas.add(new Aresta(c.getIdEstrategiaOrigem(), c.getIdEstrategiaDestino()));
                prerequisitos.computeIfAbsent(c.getIdEstrategiaDestino(), k -> new HashSet<>())
                        .add(c.getIdEstrategiaOrigem());
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível carregar as estratégias do banco de dados.", e);
        }
        if (arestas.isEmpty()) {
            System.err.println("Aviso: a tabela estrategia_conexao está vazia; as árvores ficarão sem ligações. "
                    + "Chame EstrategiaConexaoSeeder.popular(...) no DatabaseInitializer.");
        }

        treeViewport.getChildren().add(areaDaArvore);
        treeViewport.widthProperty().addListener((o, antigo, novo) -> ajustarEscala());
        treeViewport.heightProperty().addListener((o, antigo, novo) -> ajustarEscala());

        criarAbas(tipos);
    }

    // ------------------------------------------------------------------ API para a tela principal

    /** Chamado pela tela principal quando esta aba passa a ser exibida. */
    public void aoExibir() {
        atualizarEstados();
        ajustarEscala();
    }

    /** Ponto de ligação para o RF012/RF013: recebe a estratégia clicada (detalhes e ativação). */
    public void setOnEstrategiaSelecionada(Consumer<Estrategia> acao) {
        this.aoSelecionar = acao == null ? e -> { } : acao;
    }

    /** Recalcula adquirida/disponível/bloqueada de todos os nós. Chame depois de comprar uma estratégia. */
    public void atualizarEstados() {
        Set<Long> ativas = SessaoPartida.getEstadoPartidaAtual()
                .map(estado -> estado.getEstrategias().stream()
                        .map(PartidaEstrategia::getIdEstrategia)
                        .collect(Collectors.toSet()))
                .orElseGet(Collections::emptySet);

        for (ArvoreDesenhada arvore : arvores.values()) {
            arvore.nos.forEach((id, no) -> no.definirEstado(estadoDe(id, ativas)));
            for (Ligacao l : arvore.ligacoes) {
                boolean origemAtiva = ativas.contains(l.origem());
                boolean destinoAtivo = ativas.contains(l.destino());
                EstiloUtil.definirClasse(l.caminho(), "strategy-link-active", origemAtiva && destinoAtivo);
                EstiloUtil.definirClasse(l.caminho(), "strategy-link-open", origemAtiva && !destinoAtivo);
            }
        }
    }

    /**
     * Regra de liberação: uma estratégia sem pré-requisito está disponível; as demais ficam disponíveis
     * quando QUALQUER uma das que levam a elas foi adquirida. Se a regra for "todas", troque anyMatch por allMatch.
     */
    private NoEstrategia.Estado estadoDe(long idEstrategia, Set<Long> ativas) {
        if (ativas.contains(idEstrategia)) {
            return NoEstrategia.Estado.ATIVA;
        }
        Set<Long> origens = prerequisitos.getOrDefault(idEstrategia, Collections.emptySet());
        boolean liberada = origens.isEmpty() || origens.stream().anyMatch(ativas::contains);
        return liberada ? NoEstrategia.Estado.DISPONIVEL : NoEstrategia.Estado.BLOQUEADA;
    }

    // ------------------------------------------------------------------ abas

    private void criarAbas(List<TipoEstrategia> tipos) {
        for (TipoEstrategia tipo : tipos) {
            ToggleButton aba = new ToggleButton(tipo.getNome().toUpperCase(PT_BR));
            aba.setUserData(tipo.getId());
            aba.setToggleGroup(abas);
            aba.getStyleClass().addAll("strategy-tab", "strategy-type-" + tipo.getId());
            aba.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(aba, Priority.ALWAYS);
            strategyTabs.getChildren().add(aba);
        }

        // sempre há uma aba selecionada: clicar na já ativa não a desmarca
        abas.selectedToggleProperty().addListener((obs, antiga, nova) -> {
            if (nova == null) {
                if (antiga != null) {
                    antiga.setSelected(true);
                }
                return;
            }
            mostrarArvore((Long) nova.getUserData());
        });
        if (!abas.getToggles().isEmpty()) {
            abas.selectToggle(abas.getToggles().get(0));
        }
    }

    private void mostrarArvore(long idTipo) {
        arvoreAtual = arvores.computeIfAbsent(idTipo, this::construirArvore);
        areaDaArvore.getChildren().setAll(arvoreAtual.canvas);
        atualizarEstados();
        ajustarEscala();
    }

    // ------------------------------------------------------------------ desenho da árvore

    private ArvoreDesenhada construirArvore(long idTipo) {
        List<Estrategia> doTipo = estrategiasPorTipo.getOrDefault(idTipo, Collections.emptyList());
        Set<Long> ids = doTipo.stream().map(Estrategia::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        LayoutArvore layout = LayoutArvore.calcular(ids, arestas, LARGURA_NO, ALTURA_NO, ESPACO_X, PASSO_Y);

        ArvoreDesenhada arvore = new ArvoreDesenhada();
        arvore.largura = layout.largura() + 2 * MARGEM_ARVORE;
        arvore.altura = layout.altura() + 2 * MARGEM_ARVORE;

        Pane canvas = new Pane();
        canvas.setPrefSize(arvore.largura, arvore.altura);
        canvas.setMinSize(arvore.largura, arvore.altura);
        canvas.setMaxSize(arvore.largura, arvore.altura);

        // ligações primeiro, para ficarem atrás dos nós
        for (Aresta a : arestas) {
            if (!ids.contains(a.origem()) || !ids.contains(a.destino())) {
                continue;
            }
            Posicao de = layout.posicao(a.origem());
            Posicao para = layout.posicao(a.destino());
            double x1 = MARGEM_ARVORE + de.x();
            double y1 = MARGEM_ARVORE + de.y() + ALTURA_NO / 2;          // base do nó de origem
            double x2 = MARGEM_ARVORE + para.x();
            double y2 = MARGEM_ARVORE + para.y() - ALTURA_NO / 2;        // topo do nó de destino
            double yMeio = y1 + (PASSO_Y - ALTURA_NO) / 2;               // segmento horizontal logo abaixo da origem

            Path caminho = new Path(new MoveTo(x1, y1), new LineTo(x1, yMeio), new LineTo(x2, yMeio), new LineTo(x2, y2));
            caminho.setFill(null);
            caminho.setMouseTransparent(true);
            caminho.getStyleClass().addAll("strategy-link", "strategy-type-" + idTipo);
            canvas.getChildren().add(caminho);
            arvore.ligacoes.add(new Ligacao(a.origem(), a.destino(), caminho));
        }

        for (Estrategia estrategia : doTipo) {
            Posicao pos = layout.posicao(estrategia.getId());
            NoEstrategia no = new NoEstrategia(estrategia, LARGURA_NO, ALTURA_NO, criarIcone(estrategia));
            no.relocate(MARGEM_ARVORE + pos.x() - LARGURA_NO / 2, MARGEM_ARVORE + pos.y() - ALTURA_NO / 2);
            no.setOnMouseClicked(e -> aoSelecionar.accept(estrategia));
            canvas.getChildren().add(no);
            arvore.nos.put(estrategia.getId(), no);
        }

        arvore.canvas = canvas;
        return arvore;
    }

    /** Ícone do arquivo indicado em {@code estrategia.icone}; se não houver, um naipe do tipo como substituto. */
    private Node criarIcone(Estrategia estrategia) {
        String arquivo = estrategia.getIcone();
        if (arquivo != null && !arquivo.isBlank()) {
            URL url = getClass().getResource(CAMINHO_ICONES + arquivo);
            if (url != null) {
                ImageView imagem = new ImageView(new Image(url.toExternalForm()));
                imagem.setFitHeight(24);
                imagem.setPreserveRatio(true);
                return imagem;
            }
        }
        Label glifo = new Label(GLIFOS_PADRAO.getOrDefault(estrategia.getIdTipo(), "◆"));
        glifo.getStyleClass().add("strategy-node-glyph");
        return glifo;
    }

    /** Encolhe (ou amplia, até ESCALA_MAXIMA) a árvore para caber no espaço disponível. */
    private void ajustarEscala() {
        if (arvoreAtual == null) {
            return;
        }
        Insets margem = treeViewport.getPadding();
        double largura = treeViewport.getWidth() - margem.getLeft() - margem.getRight();
        double altura = treeViewport.getHeight() - margem.getTop() - margem.getBottom();
        if (largura <= 0 || altura <= 0) {
            return;
        }
        double escala = Math.min(ESCALA_MAXIMA, Math.min(largura / arvoreAtual.largura, altura / arvoreAtual.altura));
        arvoreAtual.canvas.setScaleX(escala);
        arvoreAtual.canvas.setScaleY(escala);
    }
}

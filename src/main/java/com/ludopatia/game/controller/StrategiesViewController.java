
package com.ludopatia.game.controller;

import com.ludopatia.game.infrastructure.model.entities.Estrategia;
import com.ludopatia.game.infrastructure.model.entities.EstrategiaConexao;
import com.ludopatia.game.infrastructure.model.entities.PartidaEstrategia;
import com.ludopatia.game.infrastructure.model.entities.TipoEstrategia;
import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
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
import javafx.scene.control.Button;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;

import java.net.URL;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Controller da tela de estratégias.
 *
 * Responsável pela construção das árvores,
 * seleção de estratégias, apresentação de detalhes
 * e encaminhamento das solicitações de ativação.
 *
 * As regras de negócio permanecem no EstrategiaService.
 */
public class StrategiesViewController {

    private static final Locale PT_BR =
            Locale.forLanguageTag("pt-BR");

    private static final String CAMINHO_ICONES =
            "/com/ludopatia/game/assets/images/strategies/";

    private static final Map<Long, String> GLIFOS_PADRAO =
            Map.of(1L, "♥", 2L, "♦", 3L, "♣");

    // Medidas lógicas da árvore.

    private static final double LARGURA_NO = 124;
    private static final double ALTURA_NO = 84;
    private static final double ESPACO_X = 330;
    private static final double PASSO_Y = 100;
    private static final double MARGEM_ARVORE = 20;
    private static final double ESCALA_MAXIMA = 1.15;

    // -----------------------------------------------------------
    // Componentes da árvore
    // -----------------------------------------------------------

    @FXML private HBox strategyTabs;
    @FXML private StackPane treeViewport;

    // -----------------------------------------------------------
    // Componentes do painel de detalhes
    // -----------------------------------------------------------

    @FXML private VBox detailsPanel;
    @FXML private ScrollPane detailsScroll;

    @FXML private Label selectedTitle;
    @FXML private Label selectedCategory;
    @FXML private Label selectedDescription;

    @FXML private VBox selectedEffects;
    @FXML private VBox selectedRequirements;

    @FXML private Label selectedCost;
    @FXML private Label selectedStatus;

    @FXML private Button activateButton;

    // -----------------------------------------------------------
    // Estado da seleção e da ativação
    // -----------------------------------------------------------

    private Estrategia selecionada;
    private boolean operacaoPendente;

    private final List<EstrategiaConexao> conexoes =
            new ArrayList<>();

    private Consumer<Estrategia> aoAtivar = e -> { };

    /*
     * Controle da representação visual dos detalhes.
     *
     * Evita reconstruir os efeitos e os pré-requisitos
     * a cada ciclo da simulação.
     */
    private Long idDetalhesExibidos;

    private Set<Long> adquiridasExibidas = Set.of();

    // -----------------------------------------------------------
    // Serviços e componentes auxiliares
    // -----------------------------------------------------------

    private final EstrategiaService service =
            new EstrategiaService();

    private final ToggleGroup abas =
            new ToggleGroup();

    /*
     * O Group faz o StackPane centralizar o conteúdo
     * da árvore já escalado.
     */
    private final Group areaDaArvore =
            new Group();

    private final Map<Long, TipoEstrategia> tiposPorId =
            new HashMap<>();

    private final Map<Long, Estrategia> estrategiasPorId =
            new HashMap<>();

    private final Map<Long, List<Estrategia>> estrategiasPorTipo =
            new HashMap<>();

    private final List<Aresta> arestas =
            new ArrayList<>();

    private final Map<Long, ArvoreDesenhada> arvores =
            new HashMap<>();

    private ArvoreDesenhada arvoreAtual;

    private Consumer<Estrategia> aoSelecionar = e -> { };

    private static final class ArvoreDesenhada {

        Pane canvas;

        double largura;
        double altura;

        final Map<Long, NoEstrategia> nos =
                new HashMap<>();

        final List<Ligacao> ligacoes =
                new ArrayList<>();
    }

    private record Ligacao(
            long origem,
            long destino,
            Path caminho
    ) { }

    // -----------------------------------------------------------
    // Inicialização
    // -----------------------------------------------------------

    @FXML
    private void initialize() {

        List<TipoEstrategia> tipos;

        try {

            tipos = service.listarTipos();

            for (TipoEstrategia tipo : tipos) {

                tiposPorId.put(tipo.getId(), tipo);
            }

            for (Estrategia e : service.listarEstrategias()) {

                estrategiasPorId.put(e.getId(), e);

                estrategiasPorTipo
                        .computeIfAbsent(
                                e.getIdTipo(),
                                k -> new ArrayList<>()
                        )
                        .add(e);
            }

            conexoes.addAll(service.listarConexoes());

            for (EstrategiaConexao c : conexoes) {

                arestas.add(new Aresta(
                        c.getIdEstrategiaOrigem(),
                        c.getIdEstrategiaDestino()
                ));
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Não foi possível carregar as estratégias do banco de dados.",
                    e
            );
        }

        if (arestas.isEmpty()) {

            System.err.println(
                    "Aviso: a tabela estrategia_conexao está vazia; "
                            + "as árvores ficarão sem ligações. "
                            + "Chame EstrategiaConexaoSeeder.popular(...) "
                            + "no DatabaseInitializer."
            );
        }

        // Permite acomodar o painel em telas menores.

        detailsPanel.setMinHeight(0);

        treeViewport.setMinSize(0, 0);

        treeViewport.getChildren().add(areaDaArvore);

        treeViewport.widthProperty().addListener(
                (o, antigo, novo) -> ajustarEscala()
        );

        treeViewport.heightProperty().addListener(
                (o, antigo, novo) -> ajustarEscala()
        );

        criarAbas(tipos);

        atualizarDetalhes();
    }

    // -----------------------------------------------------------
    // API para a tela principal
    // -----------------------------------------------------------

    /**
     * Chamado pela tela principal quando a aba
     * de estratégias passa a ser exibida.
     */
    public void aoExibir() {

        atualizarEstados();

        ajustarEscala();
    }

    /**
     * Recebe a ação a ser executada quando
     * uma estratégia é selecionada.
     */
    public void setOnEstrategiaSelecionada(
            Consumer<Estrategia> acao) {

        this.aoSelecionar =
                acao == null ? e -> { } : acao;
    }

    /**
     * Recebe a ação responsável por encaminhar
     * a ativação de uma estratégia.
     */
    public void setOnAtivar(
            Consumer<Estrategia> acao) {

        aoAtivar = Objects.requireNonNull(acao);
    }

    // -----------------------------------------------------------
    // Seleção de estratégias
    // -----------------------------------------------------------

    private void selecionar(Estrategia estrategia) {

        selecionada = estrategia;

        atualizarDetalhes();

        detailsScroll.setVvalue(0);

        atualizarSelecaoVisual();
    }

    private void atualizarSelecaoVisual() {

        for (ArvoreDesenhada arvore : arvores.values()) {

            arvore.nos.forEach((id, no) ->

                    EstiloUtil.definirClasse(
                            no,
                            "strategy-node-selected",
                            selecionada != null
                                    && id == selecionada.getId()
                    )
            );
        }
    }

    public void definirOperacaoPendente(
            boolean pendente) {

        operacaoPendente = pendente;

        atualizarDetalhes();
    }

    // -----------------------------------------------------------
    // Ações do painel de detalhes
    // -----------------------------------------------------------

    @FXML
    private void onAtivar() {

        if (selecionada != null
                && !activateButton.isDisabled()) {

            aoAtivar.accept(selecionada);
        }
    }

    @FXML
    private void onFecharDetalhes() {

        selecionada = null;

        atualizarDetalhes();

        atualizarSelecaoVisual();
    }

    // -----------------------------------------------------------
    // Atualização do painel de detalhes
    // -----------------------------------------------------------

    /**
     * Atualiza a representação visual da estratégia.
     *
     * As regras de ativação continuam sendo
     * consultadas no EstrategiaService.
     */
    private void atualizarDetalhes() {

        boolean possuiSelecao = selecionada != null;

        detailsPanel.setVisible(possuiSelecao);
        detailsPanel.setManaged(possuiSelecao);

        if (!possuiSelecao) {

            activateButton.setDisable(true);

            return;
        }

        // Estado atual da partida.

        EstadoPartida estado =
                SessaoPartida.obterEstadoPartida();

        List<PartidaEstrategia> adquiridas =
                estado == null
                        ? List.of()
                        : estado.getEstrategias();

        Set<Long> idsAdquiridas = adquiridas.stream()
                .map(PartidaEstrategia::getIdEstrategia)
                .collect(Collectors.toSet());

        /*
         * Identifica se outra estratégia foi selecionada.
         *
         * Nome, categoria, descrição, custo e efeitos
         * são informações estáticas do catálogo.
         */
        boolean mudouSelecao = !Objects.equals(
                idDetalhesExibidos,
                selecionada.getId()
        );

        if (mudouSelecao) {

            long idTipo = selecionada.getIdTipo();

            // Aplica a identidade cromática da árvore.

            for (long id = 1; id <= 3; id++) {

                EstiloUtil.definirClasse(
                        detailsPanel,
                        "strategy-type-" + id,
                        id == idTipo
                );
            }

            TipoEstrategia tipo =
                    tiposPorId.get(idTipo);

            selectedCategory.setText(
                    tipo == null
                            ? "ESTRATÉGIA"
                            : tipo.getNome().toUpperCase(PT_BR)
            );

            selectedTitle.setText(
                    selecionada.getTitulo()
            );

            selectedDescription.setText(
                    selecionada.getDescricao()
            );

            selectedCost.setText(
                    Integer.toString(
                            selecionada.getCustoInfluencia()
                    )
            );

            preencherEfeitos(selecionada);
        }

        /*
         * Os pré-requisitos precisam ser atualizados
         * quando outra estratégia é selecionada ou
         * quando o conjunto de estratégias adquiridas muda.
         */
        if (mudouSelecao
                || !idsAdquiridas.equals(adquiridasExibidas)) {

            preencherPreRequisitos(
                    selecionada,
                    idsAdquiridas
            );

            adquiridasExibidas = Set.copyOf(idsAdquiridas);
        }

        idDetalhesExibidos = selecionada.getId();

        /*
         * A regra de ativação é consultada em todas
         * as atualizações, pois o saldo de influência
         * e o estado da partida podem mudar a cada ciclo.
         */
        String motivo = EstrategiaService.motivoBloqueio(
                estado == null ? null : estado.getPartida(),
                selecionada,
                adquiridas,
                conexoes
        );

        boolean adquirida = idsAdquiridas.contains(
                selecionada.getId()
        );

        // Atualiza o botão e a mensagem de impedimento.

        atualizarAreaAtivacao(motivo, adquirida);
    }

    // -----------------------------------------------------------
    // Efeitos da estratégia
    // -----------------------------------------------------------

    /**
     * Preenche a lista de efeitos cadastrados
     * na estratégia selecionada.
     *
     * Este método não calcula probabilidades
     * nem modifica o estado da simulação.
     */
    private void preencherEfeitos(
            Estrategia estrategia) {

        selectedEffects.getChildren().clear();

        adicionarEfeito(
                "Exposição",
                estrategia.getValorExposicao()
        );

        adicionarEfeito(
                "Conversão",
                estrategia.getValorConversao()
        );

        adicionarEfeito(
                "Retenção",
                estrategia.getValorRetencao()
        );

        adicionarEfeito(
                "Agravamento",
                estrategia.getValorAgravamento()
        );

        adicionarEfeito(
                "Recuperação",
                estrategia.getValorRecuperacao()
        );

        adicionarEfeito(
                "Conscientização",
                estrategia.getValorConscientizacao()
        );

        adicionarEfeito(
                "Expansão",
                estrategia.getValorExpansao()
        );

        // Estratégias sem efeitos numéricos cadastrados.

        if (selectedEffects.getChildren().isEmpty()) {

            Label aviso = new Label(
                    "Nenhum efeito numérico cadastrado."
            );

            aviso.getStyleClass().add(
                    "strategy-detail-note"
            );

            aviso.setWrapText(true);
            aviso.setMaxWidth(Double.MAX_VALUE);
            aviso.setMinHeight(Region.USE_PREF_SIZE);

            selectedEffects.getChildren().add(aviso);
        }
    }

    /**
     * Cria uma linha de efeito.
     *
     * Exemplo:
     *
     * ▲ Exposição       +2%
     * ▼ Recuperação     -1%
     *
     * Efeitos iguais a zero não são apresentados.
     */
    private void adicionarEfeito(
            String nome,
            double valor) {

        if (valor == 0.0) {
            return;
        }

        boolean positivo = valor > 0;

        String classeSinal = positivo
                ? "strategy-effect-positive"
                : "strategy-effect-negative";

        // Indicador visual do sinal do efeito.

        Label icone = new Label(
                positivo ? "▲" : "▼"
        );

        icone.getStyleClass().addAll(
                "strategy-effect-icon",
                classeSinal
        );

        // Nome do atributo afetado.

        Label atributo = new Label(nome);

        atributo.getStyleClass().add(
                "strategy-effect-name"
        );

        atributo.setWrapText(true);
        atributo.setMinWidth(0);
        atributo.setMinHeight(Region.USE_PREF_SIZE);

        // Espaço flexível entre o atributo e o valor.

        Region espaco = new Region();

        HBox.setHgrow(espaco, Priority.ALWAYS);

        // Valor formatado como percentual.

        NumberFormat formato =
                NumberFormat.getPercentInstance(PT_BR);

        formato.setMinimumFractionDigits(0);
        formato.setMaximumFractionDigits(2);

        String percentual =
                (positivo ? "+" : "")
                        + formato.format(valor);

        Label efeito = new Label(percentual);

        efeito.getStyleClass().addAll(
                "strategy-effect-value",
                classeSinal
        );

        efeito.setMinWidth(Region.USE_PREF_SIZE);

        // Montagem da linha.

        HBox linha = new HBox(
                icone,
                atributo,
                espaco,
                efeito
        );

        linha.getStyleClass().add(
                "strategy-effect-row"
        );

        selectedEffects.getChildren().add(linha);
    }

    // -----------------------------------------------------------
    // Pré-requisitos da estratégia
    // -----------------------------------------------------------

    /**
     * Apresenta as estratégias predecessoras.
     *
     * A regra existente permite ativar a estratégia
     * quando pelo menos uma das origens foi adquirida.
     *
     * A validação efetiva continua sendo realizada
     * pelo EstrategiaService.
     */
    private void preencherPreRequisitos(
            Estrategia estrategia,
            Set<Long> adquiridas) {

        selectedRequirements.getChildren().clear();

        List<Long> origens = conexoes.stream()

                .filter(c ->
                        c.getIdEstrategiaDestino()
                                == estrategia.getId()
                )

                .map(EstrategiaConexao::getIdEstrategiaOrigem)

                .distinct()

                .toList();

        // Estratégia sem predecessoras.

        if (origens.isEmpty()) {

            Label aviso = new Label(
                    "Nenhum pré-requisito."
            );

            aviso.getStyleClass().add(
                    "strategy-detail-note"
            );

            aviso.setWrapText(true);
            aviso.setMinHeight(Region.USE_PREF_SIZE);

            selectedRequirements.getChildren().add(aviso);

            return;
        }

        /*
         * Quando existem múltiplas origens,
         * informa explicitamente que basta uma delas.
         */
        if (origens.size() > 1) {

            Label orientacao = new Label(
                    "Requer pelo menos uma das estratégias abaixo:"
            );

            orientacao.getStyleClass().add(
                    "strategy-detail-note"
            );

            orientacao.setWrapText(true);
            orientacao.setMaxWidth(Double.MAX_VALUE);
            orientacao.setMinHeight(Region.USE_PREF_SIZE);

            selectedRequirements.getChildren().add(
                    orientacao
            );
        }

        // Monta uma linha para cada predecessora.

        for (long idOrigem : origens) {

            Estrategia requisito =
                    estrategiasPorId.get(idOrigem);

            String nome = requisito == null

                    ? "Estratégia #" + idOrigem

                    : requisito.getTitulo();

            boolean atendido =
                    adquiridas.contains(idOrigem);

            Label icone = new Label(
                    atendido ? "✓" : "×"
            );

            icone.getStyleClass().addAll(
                    "strategy-requirement-icon",

                    atendido
                            ? "strategy-requirement-met"
                            : "strategy-requirement-pending"
            );

            Label titulo = new Label(nome);

            titulo.getStyleClass().add(
                    "strategy-requirement-name"
            );

            titulo.setWrapText(true);
            titulo.setMinWidth(0);
            titulo.setMinHeight(Region.USE_PREF_SIZE);

            HBox.setHgrow(titulo, Priority.ALWAYS);

            HBox linha = new HBox(
                    icone,
                    titulo
            );

            linha.getStyleClass().add(
                    "strategy-requirement-row"
            );

            selectedRequirements.getChildren().add(
                    linha
            );
        }
    }

    // -----------------------------------------------------------
    // Área de ativação
    // -----------------------------------------------------------

    /**
     * Atualiza apenas a apresentação do estado
     * de disponibilidade da estratégia.
     *
     * Não implementa novas regras de negócio.
     */
    private void atualizarAreaAtivacao(
            String motivo,
            boolean adquirida) {

        String mensagem;

        if (operacaoPendente) {

            mensagem = "Salvando…";

        } else {

            mensagem = motivo;
        }

        boolean exibirMensagem = mensagem != null;

        selectedStatus.setText(
                exibirMensagem ? mensagem : ""
        );

        selectedStatus.setVisible(exibirMensagem);
        selectedStatus.setManaged(exibirMensagem);

        EstiloUtil.definirClasse(
                selectedStatus,
                "strategy-status-ok",
                !operacaoPendente
                        && (adquirida || motivo == null)
        );

        // Texto do botão conforme o estado atual.

        if (operacaoPendente) {

            activateButton.setText(
                    "AGUARDE…"
            );

        } else if (adquirida) {

            activateButton.setText(
                    "✓  ESTRATÉGIA ATIVADA"
            );

        } else {

            activateButton.setText(
                    "▶  ATIVAR ESTRATÉGIA"
            );
        }

        /*
         * Mesma condição de bloqueio da implementação
         * original.
         */
        activateButton.setDisable(
                operacaoPendente || motivo != null
        );
    }

    // -----------------------------------------------------------
    // Atualização dos estados da árvore
    // -----------------------------------------------------------

    /**
     * Recalcula os estados dos nós e das ligações.
     */
    public void atualizarEstados() {

        EstadoPartida estado =
                SessaoPartida.obterEstadoPartida();

        Set<Long> ativas = estado == null

                ? Collections.emptySet()

                : estado.getEstrategias()
                .stream()
                .map(PartidaEstrategia::getIdEstrategia)
                .collect(Collectors.toSet());

        for (ArvoreDesenhada arvore : arvores.values()) {

            arvore.nos.forEach((id, no) ->

                    no.definirEstado(
                            estadoDe(id, ativas, estado)
                    )
            );

            for (Ligacao l : arvore.ligacoes) {

                boolean origemAtiva =
                        ativas.contains(l.origem());

                boolean destinoAtivo =
                        ativas.contains(l.destino());

                EstiloUtil.definirClasse(
                        l.caminho(),
                        "strategy-link-active",
                        origemAtiva && destinoAtivo
                );

                EstiloUtil.definirClasse(
                        l.caminho(),
                        "strategy-link-open",
                        origemAtiva && !destinoAtivo
                );
            }
        }

        atualizarDetalhes();
    }

    /**
     * A cor do nó utiliza as mesmas regras
     * que o serviço de ativação.
     */
    private NoEstrategia.Estado estadoDe(
            long idEstrategia,
            Set<Long> ativas,
            EstadoPartida estado) {

        if (ativas.contains(idEstrategia)) {

            return NoEstrategia.Estado.ATIVA;
        }

        String motivo = EstrategiaService.motivoBloqueio(

                estado == null
                        ? null
                        : estado.getPartida(),

                estrategiasPorId.get(idEstrategia),

                estado == null
                        ? List.of()
                        : estado.getEstrategias(),

                conexoes
        );

        return motivo == null

                ? NoEstrategia.Estado.DISPONIVEL

                : NoEstrategia.Estado.BLOQUEADA;
    }

    // -----------------------------------------------------------
    // Abas
    // -----------------------------------------------------------

    private void criarAbas(
            List<TipoEstrategia> tipos) {

        for (TipoEstrategia tipo : tipos) {

            ToggleButton aba = new ToggleButton(
                    tipo.getNome().toUpperCase(PT_BR)
            );

            aba.setUserData(tipo.getId());

            aba.setToggleGroup(abas);

            aba.getStyleClass().addAll(
                    "strategy-tab",
                    "strategy-type-" + tipo.getId()
            );

            aba.setMaxWidth(Double.MAX_VALUE);

            HBox.setHgrow(aba, Priority.ALWAYS);

            strategyTabs.getChildren().add(aba);
        }

        /*
         * Sempre há uma aba selecionada.
         * Clicar na aba ativa não a desmarca.
         */
        abas.selectedToggleProperty().addListener(
                (obs, antiga, nova) -> {

                    if (nova == null) {

                        if (antiga != null) {

                            antiga.setSelected(true);
                        }

                        return;
                    }

                    mostrarArvore(
                            (Long) nova.getUserData()
                    );
                }
        );

        if (!abas.getToggles().isEmpty()) {

            abas.selectToggle(
                    abas.getToggles().get(0)
            );
        }
    }

    private void mostrarArvore(long idTipo) {

        if (selecionada != null
                && selecionada.getIdTipo() != idTipo) {

            selecionada = null;
        }

        arvoreAtual = arvores.computeIfAbsent(
                idTipo,
                this::construirArvore
        );

        areaDaArvore.getChildren().setAll(
                arvoreAtual.canvas
        );

        atualizarEstados();

        atualizarSelecaoVisual();

        ajustarEscala();
    }

    // -----------------------------------------------------------
    // Construção da árvore
    // -----------------------------------------------------------

    private ArvoreDesenhada construirArvore(
            long idTipo) {

        List<Estrategia> doTipo =
                estrategiasPorTipo.getOrDefault(
                        idTipo,
                        Collections.emptyList()
                );

        Set<Long> ids = doTipo.stream()

                .map(Estrategia::getId)

                .collect(
                        Collectors.toCollection(
                                LinkedHashSet::new
                        )
                );

        LayoutArvore layout = LayoutArvore.calcular(
                ids,
                arestas,
                LARGURA_NO,
                ALTURA_NO,
                ESPACO_X,
                PASSO_Y
        );

        ArvoreDesenhada arvore =
                new ArvoreDesenhada();

        arvore.largura =
                layout.largura() + 2 * MARGEM_ARVORE;

        arvore.altura =
                layout.altura() + 2 * MARGEM_ARVORE;

        Pane canvas = new Pane();

        canvas.setPrefSize(
                arvore.largura,
                arvore.altura
        );

        canvas.setMinSize(
                arvore.largura,
                arvore.altura
        );

        canvas.setMaxSize(
                arvore.largura,
                arvore.altura
        );

        // Ligações primeiro, atrás dos nós.

        for (Aresta a : arestas) {

            if (!ids.contains(a.origem())
                    || !ids.contains(a.destino())) {

                continue;
            }

            Posicao de = layout.posicao(a.origem());

            Posicao para = layout.posicao(a.destino());

            double x1 =
                    MARGEM_ARVORE + de.x();

            double y1 =
                    MARGEM_ARVORE + de.y() + ALTURA_NO / 2;

            double x2 =
                    MARGEM_ARVORE + para.x();

            double y2 =
                    MARGEM_ARVORE + para.y() - ALTURA_NO / 2;

            double yMeio =
                    y1 + (PASSO_Y - ALTURA_NO) / 2;

            Path caminho = new Path(

                    new MoveTo(x1, y1),

                    new LineTo(x1, yMeio),

                    new LineTo(x2, yMeio),

                    new LineTo(x2, y2)
            );

            caminho.setFill(null);

            caminho.setMouseTransparent(true);

            caminho.getStyleClass().addAll(
                    "strategy-link",
                    "strategy-type-" + idTipo
            );

            canvas.getChildren().add(caminho);

            arvore.ligacoes.add(
                    new Ligacao(
                            a.origem(),
                            a.destino(),
                            caminho
                    )
            );
        }

        // Construção dos nós.

        for (Estrategia estrategia : doTipo) {

            Posicao pos =
                    layout.posicao(estrategia.getId());

            NoEstrategia no = new NoEstrategia(
                    estrategia,
                    LARGURA_NO,
                    ALTURA_NO,
                    criarIcone(estrategia)
            );

            no.relocate(

                    MARGEM_ARVORE
                            + pos.x()
                            - LARGURA_NO / 2,

                    MARGEM_ARVORE
                            + pos.y()
                            - ALTURA_NO / 2
            );

            no.setOnMouseClicked(evento -> {

                if (evento.getButton()
                        == MouseButton.PRIMARY) {

                    selecionar(estrategia);

                    aoSelecionar.accept(estrategia);

                    evento.consume();
                }
            });

            canvas.getChildren().add(no);

            arvore.nos.put(
                    estrategia.getId(),
                    no
            );
        }

        arvore.canvas = canvas;

        return arvore;
    }

    // -----------------------------------------------------------
    // Ícones
    // -----------------------------------------------------------

    /**
     * Carrega o ícone indicado no catálogo.
     *
     * Quando não houver imagem disponível,
     * utiliza um naipe como substituto.
     */
    private Node criarIcone(Estrategia estrategia) {

        String arquivo = estrategia.getIcone();

        if (arquivo != null && !arquivo.isBlank()) {

            URL url = getClass().getResource(
                    CAMINHO_ICONES + arquivo
            );

            if (url != null) {

                ImageView imagem = new ImageView(
                        new Image(url.toExternalForm())
                );

                imagem.setFitHeight(24);

                imagem.setPreserveRatio(true);

                return imagem;
            }
        }

        Label glifo = new Label(
                GLIFOS_PADRAO.getOrDefault(
                        estrategia.getIdTipo(),
                        "◆"
                )
        );

        glifo.getStyleClass().add(
                "strategy-node-glyph"
        );

        return glifo;
    }

    // -----------------------------------------------------------
    // Dimensionamento da árvore
    // -----------------------------------------------------------

    /**
     * Encolhe ou amplia a árvore para caber
     * no espaço disponível.
     */
    private void ajustarEscala() {

        if (arvoreAtual == null) {

            return;
        }

        Insets margem =
                treeViewport.getPadding();

        double largura = treeViewport.getWidth()

                - margem.getLeft()

                - margem.getRight();

        double altura = treeViewport.getHeight()

                - margem.getTop()

                - margem.getBottom();

        if (largura <= 0 || altura <= 0) {

            return;
        }

        double escala = Math.min(

                ESCALA_MAXIMA,

                Math.min(
                        largura / arvoreAtual.largura,
                        altura / arvoreAtual.altura
                )
        );

        arvoreAtual.canvas.setScaleX(escala);

        arvoreAtual.canvas.setScaleY(escala);
    }
}

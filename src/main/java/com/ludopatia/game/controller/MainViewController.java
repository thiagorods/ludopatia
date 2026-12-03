package com.ludopatia.game.controller;

import com.almasb.fxgl.dsl.FXGL;
import com.ludopatia.game.engine.ConfiguracaoSimulacao;
import com.ludopatia.game.engine.ControladorTemporalSimulacao;
import com.ludopatia.game.engine.MotorSimulacao;
import com.ludopatia.game.engine.ResultadoCiclo;
import com.ludopatia.game.infrastructure.model.entities.Estrategia;
import com.ludopatia.game.infrastructure.model.entities.StatusPartida;
import com.ludopatia.game.service.EstrategiaService;
import com.ludopatia.game.infrastructure.model.entities.EstadoPartida;
import com.ludopatia.game.infrastructure.model.entities.Pais;
import com.ludopatia.game.infrastructure.model.entities.Partida;
import com.ludopatia.game.infrastructure.model.entities.PartidaPais;
import com.ludopatia.game.service.PartidaService;
import com.ludopatia.game.service.PaisService;
import com.ludopatia.game.session.SessaoPartida;
import com.ludopatia.game.utils.EstiloUtil;
import com.ludopatia.game.utils.FaixaAtributo;
import com.ludopatia.game.view.map.GeometriaMapa;
import com.ludopatia.game.view.map.MapaView;
import javafx.fxml.FXML;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Controller da tela principal (main-view.fxml).
 *
 * Nesta etapa ele faz três coisas: monta o mapa interativo dentro de {@code mapContainer}, carrega os
 * países do banco e preenche o painel "PAÍS EM FOCO" quando um país é selecionado (o painel fica
 * oculto enquanto não há seleção).
 *
 * Os atributos dinâmicos (expostos, jogadores etc.) ainda aparecem como "—": dependem do motor da
 * simulação (PaisEstado), que ainda não existe.
 */
public class MainViewController {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    /** Ciclo zero = 01/01/2026; ciclo 450 = 27/03/2027. */
    private static final LocalDate DATA_INICIAL = LocalDate.of(2026, 1, 1);
    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final String CAMINHO_BANDEIRAS = "/com/ludopatia/game/assets/images/main/";
    private static final String BANDEIRA_PADRAO = "default-country.png";
    private static final String SEM_DADO = "0";

    // Medidas dos painéis sobrepostos ao mapa. Devem acompanhar main-view.css (.side-menu e .country-panel)
    // e as margens de 15 px do FXML. Servem para o mapa deslizar um país que ficaria escondido atrás de um painel.
    private static final double MARGEM_PAINEIS = 15;
    private static final double LARGURA_MENU_LATERAL = 243;
    private static final double LARGURA_PAINEL_PAIS = 230;
    private static final double FOLGA_ENTRE_PAINEL_E_MAPA = 16;

    @FXML private Label countryReachedNumber;
    @FXML private Label totalPlayersNumber;
    @FXML private Label totalInfluenceNumber;
    @FXML private Label gameDateValue;

    @FXML private Pane mapContainer;
    @FXML private VBox countryPanel;
    @FXML private VBox newsPanel;

    /* Tela de estratégias, incluída com fx:include (fx:id="strategiesView"). O JavaFX injeta a raiz da tela em
     * strategiesView e o controller dela em strategiesViewController (fx:id + "Controller"). */
    @FXML private Parent strategiesView;
    @FXML private StrategiesViewController strategiesViewController;

    @FXML private HBox sideMenuMapOption;
    @FXML private HBox sideMenuStrategiesOption;
    @FXML private HBox sideMenuResourcesOption;

    @FXML private HBox initialCountryOption;

    @FXML private ImageView countryFlag;
    @FXML private Label countryName;
    @FXML private Label countryStatus;
    @FXML private Label countryDescription;
    @FXML private Label countryPopulation;

    @FXML private Label attrAcessibilidade;
    @FXML private Label attrReceptividade;
    @FXML private Label attrVulnerabilidade;
    @FXML private Label attrResistencia;
    @FXML private Label attrBonusExpansao;

    @FXML private Label dynNaoExpostos;
    @FXML private Label dynExpostos;
    @FXML private Label dynJogadores;
    @FXML private Label dynRecorrentes;
    @FXML private Label dynEmRisco;
    @FXML private Label dynRecuperados;
    @FXML private Label dynFalencia;

    private final Map<Integer, Pais> paisesPorId = new HashMap<>();
    private final Map<Integer, GeometriaMapa.FormaPais> formasPorId = new HashMap<>();
    private final Map<String, Image> cacheBandeiras = new HashMap<>();
    private final Tooltip dicaDescricao = new Tooltip();

    private MapaView mapa;
    private MotorSimulacao motor;
    private ControladorTemporalSimulacao temporizador;
    private final PartidaService partidaService = new PartidaService();
    /** Escritas SQLite fora da JavaFX Application Thread; no máximo um ciclo pendente. */
    private final ExecutorService ioSimulacao = Executors.newSingleThreadExecutor(r -> {
        Thread worker = new Thread(r, "ludopatia-simulacao-db");
        worker.setDaemon(true);
        return worker;
    });

    private final Map<Aba, Node> visoes = new EnumMap<>(Aba.class);
    private final Map<Aba, Node> opcoesMenu = new EnumMap<>(Aba.class);

    private final String nomeEmpresa = FXGL.gets("nomeEmpresa");

    @FXML
    private void initialize() {
        atualizarDataPartida(0); // Antes de iniciar a partida, exibir o dia inicial.
        dicaDescricao.setWrapText(true);
        dicaDescricao.setMaxWidth(320);
        Tooltip.install(countryDescription, dicaDescricao);

        carregarPaises();
        construirMapa();
        configurarMotor();

        /* Vinculando elementos do cabeçalho com variáveis de estado da partida */
        totalInfluenceNumber.textProperty().bind(FXGL.getip("valorInfluencia").asString());

        configurarNavegacao();
    }

    // ------------------------------------------------------------------ exibição
    public void aoExibir() {
        if (SessaoPartida.obterPartidaConfig().idPaisInicial() == -1) {
            System.out.println("Escolha o país onde " + nomeEmpresa + " deve iniciar!");
        }
        EstadoPartida atual = SessaoPartida.obterEstadoPartida();
        if (atual != null) {
            atualizarInterfaceSimulacao(atual);
            if (atual.getPartida().getStatus() == StatusPartida.EM_ANDAMENTO
                    && atual.getNumPaisesAtivos() > 0 && !temporizador.isExecutando()) {
                temporizador.iniciar();
            }
        }
    }

    // ------------------------------------------------------------------ montagem

    private void carregarPaises() {
        try {
            for (Pais pais : new PaisService().listarPaises()) {
                paisesPorId.put(pais.getId(), pais);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Não foi possível carregar os países do banco de dados.", e);
        }
    }

    private void construirMapa() {
        GeometriaMapa geometria = GeometriaMapa.carregar();

        for (GeometriaMapa.FormaPais forma : geometria.paises) {
            if (!paisesPorId.containsKey(forma.paisId)) {
                throw new IllegalStateException("O mapa tem o país " + forma.codigo + " (paisId " + forma.paisId
                        + ") que não existe na tabela `pais`.");
            }
            formasPorId.put(forma.paisId, forma);
        }

        mapa = new MapaView(geometria);
        // o Pane não redimensiona filhos sozinho: o mapa acompanha o tamanho do container
        mapa.prefWidthProperty().bind(mapContainer.widthProperty());
        mapa.prefHeightProperty().bind(mapContainer.heightProperty());
        mapa.setAreaSobreposta(new Insets(
                0,
                LARGURA_PAINEL_PAIS + MARGEM_PAINEIS + FOLGA_ENTRE_PAINEL_E_MAPA,
                0,
                LARGURA_MENU_LATERAL + MARGEM_PAINEIS + FOLGA_ENTRE_PAINEL_E_MAPA));
        mapa.setOnPaisSelecionado(this::aoSelecionarPais);

        mapContainer.getChildren().add(mapa);
    }

    // ------------------------------------------------------------------ seleção de país

    /** Chamado pelo mapa com o id do país clicado, ou {@code null} quando a seleção é limpa. */
    private void aoSelecionarPais(Integer paisId) {
        Pais pais = paisId == null ? null : paisesPorId.get(paisId);
        if (pais == null) {
            definirPainelVisivel((Node) countryPanel,false);
            return;
        }

        preencherPainel(pais, formasPorId.get(paisId));
        definirPainelVisivel((Node) countryPanel, true);
        mapa.garantirVisivel(paisId);

        int idPaisInicial = FXGL.geti("idPaisInicial");

        /* Se um país inicial já tiver sido escolhido, esconde o botão de seleção */
        definirInitialCountryOptionVisivel(idPaisInicial == -1);
    }

    public void definirInitialCountryOptionVisivel(boolean visivel) {
        initialCountryOption.setVisible(visivel);
        initialCountryOption.setManaged(visivel);
    }

    private void definirPainelVisivel(Node no, boolean visivel) {
        no.setVisible(visivel);
        no.setManaged(visivel);       // oculto não ocupa espaço no StackPane
    }

    private void preencherPainel(Pais pais, GeometriaMapa.FormaPais forma) {
        countryName.setText(pais.getNome());
        countryStatus.setText(pais.getCategoria().name().replace("_", " "));
        countryDescription.setText(pais.getDescricao());
        dicaDescricao.setText(pais.getDescricao());
        countryPopulation.setText(NumberFormat.getIntegerInstance(PT_BR).format(pais.getPopulacaoTotal()));

        attrAcessibilidade.setText(formatarAtributo(pais.getAcessibilidade()));
        attrReceptividade.setText(formatarAtributo(pais.getReceptividade()));
        attrVulnerabilidade.setText(formatarAtributo(pais.getVulnerabilidade()));
        attrResistencia.setText(formatarAtributo(pais.getResistencia()));
        // O catálogo armazena percentuais como 40.0 (Brasil), não como fração 0.40.
        NumberFormat percentual = NumberFormat.getPercentInstance(PT_BR);
        percentual.setMaximumFractionDigits(2);
        attrBonusExpansao.setText(percentual.format(pais.getBonusExpansaoPercentual() / 100.0));

        EstadoPartida estadoPartida = SessaoPartida.obterEstadoPartida();
        PartidaPais paisDadosDinamicos = null;
        if (estadoPartida != null) {
            paisDadosDinamicos = estadoPartida.buscarPaisPorId(pais.getId()).orElse(null);
        }
        limparDadosDinamicos(paisDadosDinamicos);
        countryFlag.setImage(carregarBandeira(forma == null ? null : forma.bandeira));
        countryFlag.getStyleClass().clear();
        countryFlag.setStyle("country-flag");
    }

    private static String formatarAtributo(int valor) {
        return valor + " · " + FaixaAtributo.rotulo(valor);
    }

    /** Preenche os indicadores com o estado mais recente do país selecionado. */
    private void limparDadosDinamicos(PartidaPais pais) {
        if (pais == null) {
            for (Label label : new Label[]{dynNaoExpostos, dynExpostos, dynJogadores, dynRecorrentes,
                    dynEmRisco, dynRecuperados, dynFalencia}) {
                label.setText(SEM_DADO);
            }
        } else {
            NumberFormat formato = NumberFormat.getIntegerInstance(PT_BR);
            dynNaoExpostos.setText(formato.format(pais.getNumNaoExpostos()));
            dynExpostos.setText(formato.format(pais.getNumExpostos()));
            dynJogadores.setText(formato.format(pais.getNumJogadores()));
            dynRecuperados.setText(formato.format(pais.getNumRecuperados()));
            dynRecorrentes.setText(formato.format(pais.getNumJogadoresRecorrentes()));
            dynEmRisco.setText(formato.format(pais.getNumJogadoresEmRisco()));
            dynFalencia.setText(formato.format(pais.getNumJogadoresEmFalencia()));
        }

    }

    private Image carregarBandeira(String arquivo) {
        String nome = (arquivo == null || arquivo.isBlank()) ? BANDEIRA_PADRAO : arquivo;
        return cacheBandeiras.computeIfAbsent(nome, n -> {
            URL url = getClass().getResource(CAMINHO_BANDEIRAS + n);
            if (url == null) {
                url = getClass().getResource(CAMINHO_BANDEIRAS + BANDEIRA_PADRAO);
            }
            return new Image(url.toExternalForm());
        });
    }

    @FXML
    protected void onEscolherPaisInicialButtonClicked() {
        // getPaisSelecionado() retorna null quando nenhum país está selecionado.
        Integer idPaisSelecionado = mapa.getPaisSelecionado();
        if (idPaisSelecionado == null) {
            return;
        }

        Pais paisSelecionado = paisesPorId.get(idPaisSelecionado);
        if (paisSelecionado == null) {
            return;
        }

        if (paisSelecionado.getNome().equalsIgnoreCase("China")) {
            FXGL.getDialogService().showMessageBox(
                    "A China não pode ser escolhida como país inicial na versão 3.");
            return;
        }

        String textoConfirmacao =
                "Iniciar em " + paisSelecionado.getNome() + "?";

        FXGL.getDialogService().showConfirmationBox(
                textoConfirmacao,
                confirmou -> {
                    if (!confirmou) {
                        return;
                    }

                    try {
                        // Persistir antes de publicar no estado global e no mapa.
                        EstadoPartida criado = partidaService.criarPartida(
                                nomeEmpresa, idPaisSelecionado);
                        EstadoPartida inicializado = motor.inicializarPartida(criado);
                        partidaService.salvarPartida(inicializado);
                        // Recarregar após a avaliação transacional dos marcos.
                        EstadoPartida persistido = partidaService.recuperarPartida(
                                criado.getPartida().getId());
                        SessaoPartida.definirEstadoPartidaAtual(persistido);
                        FXGL.set("idPaisInicial", persistido.getPartida().getIdPaisInicial());
                        atualizarInterfaceSimulacao(persistido);
                        temporizador.iniciar();
                    } catch (SQLException | RuntimeException e) {
                        temporizador.encerrar();
                        System.err.println("Falha ao iniciar a simulação: " + e.getMessage());
                        e.printStackTrace();
                        FXGL.getDialogService().showMessageBox(
                                "Não foi possível iniciar a simulação. "
                                        + "Consulte o console para detalhes.");
                    }
                }
        );
    }

    // ------------------------------------------------------------------ motor de simulação

    /** O grafo vem do mapa.json já carregado; o motor recebe só IDs, nunca o MapaView. */
    private Map<Integer, List<Integer>> montarConexoes() {
        Map<String, Integer> idPorCodigo = new HashMap<>();
        for (GeometriaMapa.FormaPais f : formasPorId.values()) {
            idPorCodigo.put(f.codigo, f.paisId);
        }
        Map<Integer, List<Integer>> resultado = new HashMap<>();
        for (GeometriaMapa.FormaPais f : formasPorId.values()) {
            List<Integer> vizinhos = new ArrayList<>();
            for (String codigo : f.conexoes) {
                Integer id = idPorCodigo.get(codigo);
                if (id == null) throw new IllegalStateException("Conexão desconhecida: " + codigo);
                vizinhos.add(id);
            }
            resultado.put(f.paisId, vizinhos);
        }
        return resultado;
    }

    private void configurarMotor() {
        try {
            List<Estrategia> estrategias = new EstrategiaService().listarEstrategias();
            motor = new MotorSimulacao(paisesPorId, montarConexoes(), estrategias);
            temporizador = new ControladorTemporalSimulacao(
                    motor,
                    SessaoPartida::obterEstadoPartida,
                    this::aoConcluirCiclo,
                    ConfiguracaoSimulacao.SEGUNDOS_POR_CICLO);
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao configurar motor da simulação", e);
        }
    }

    /** Invocado pelo onUpdate(tpf) da LudopatiaApp a cada frame do FXGL. */
    public void aoAtualizar(double tpf) {
        if (temporizador == null || !temporizador.isExecutando()) return;
        try {
            temporizador.atualizar(tpf);
        } catch (RuntimeException e) {
            temporizador.pausar();
            System.err.println("Motor pausado devido a uma falha no ciclo: " + e.getMessage());
            e.printStackTrace();
            FXGL.getDialogService().showMessageBox(
                    "A simulação foi pausada após uma falha. Consulte o console.");
        }
    }

    /**
     * Um ciclo é calculado em memória no game loop e persistido fora da thread
     * JavaFX. Enquanto há gravação pendente, o temporizador fica suspenso.
     * A sessão e a interface só recebem o novo estado após o commit.
     */
    private void aoConcluirCiclo(ResultadoCiclo resultado) {
        EstadoPartida antes = SessaoPartida.obterEstadoPartida();
        temporizador.pausar();
        ioSimulacao.execute(() -> {
            try {
                partidaService.salvarPartida(resultado.estadoAtualizado());
                EstadoPartida persistido = partidaService.recuperarPartida(
                        resultado.estadoAtualizado().getPartida().getId());
                Platform.runLater(() -> {
                    if (SessaoPartida.obterEstadoPartida() != antes) {
                        // Outra sessão foi carregada enquanto o banco persistia.
                        temporizador.encerrar();
                        return;
                    }
                    SessaoPartida.definirEstadoPartidaAtual(persistido);
                    atualizarInterfaceSimulacao(persistido);
                    for (var evento : resultado.expansoes()) {
                        mapa.animarExpansao(evento.idPaisOrigem(), evento.idPaisDestino(),
                                () -> mapa.definirAtivo(evento.idPaisDestino(), true));
                    }
                    if (persistido.getPartida().getStatus() != StatusPartida.EM_ANDAMENTO) {
                        temporizador.encerrar();
                        FXGL.getDialogService().showMessageBox(
                                persistido.getPartida().getStatus() == StatusPartida.VITORIA
                                        ? "Partida encerrada: condição de vitória atingida."
                                        : "Partida encerrada: limite de ciclos atingido.");
                    } else {
                        temporizador.retomar();
                    }
                });
            } catch (SQLException | RuntimeException e) {
                Platform.runLater(() -> {
                    temporizador.pausar();
                    System.err.println("Falha ao persistir ciclo: " + e.getMessage());
                    e.printStackTrace();
                    FXGL.getDialogService().showMessageBox(
                            "O motor foi pausado porque não foi possível salvar o ciclo.");
                });
            }
        });
    }

    /** Data derivada do ciclo persistido: não usa o relógio do computador. */
    private void atualizarDataPartida(int ciclo) {
        if (ciclo < 0 || ciclo > ConfiguracaoSimulacao.CICLOS_MAXIMOS) {
            throw new IllegalArgumentException("Ciclo fora do intervalo da partida: " + ciclo);
        }
        gameDateValue.setText(DATA_INICIAL.plusDays(ciclo).format(FORMATO_DATA));
    }

    private void atualizarInterfaceSimulacao(EstadoPartida estado) {
        Partida partida = estado.getPartida();
        atualizarDataPartida(partida.getCiclo());
        FXGL.set("valorCiclo", partida.getCiclo());
        FXGL.set("valorInfluencia", partida.getValorInfluencia());
        FXGL.set("numApostadores", estado.getNumApostadores());
        countryReachedNumber.setText(Long.toString(estado.getNumPaisesAtivos()));
        totalPlayersNumber.setText(NumberFormat.getIntegerInstance(PT_BR)
                .format(estado.getNumApostadores()));

        // Intensidade visual = proporção histórica de exposição (EX acumulado / N).
        // Países inativos permanecem apagados; nenhuma intensidade é inventada.
        for (PartidaPais p : estado.getPaises()) {
            Pais catalogo = paisesPorId.get(p.getIdPais());
            double intensidade = p.getNumExpostosAcumulado()
                    / (double) catalogo.getPopulacaoTotal();
            mapa.definirIntensidade(p.getIdPais(), intensidade);
            mapa.definirAtivo(p.getIdPais(), p.isAtivo());
        }
        Integer idSelecionado = mapa.getPaisSelecionado();
        if (idSelecionado != null) {
            Pais selecionado = paisesPorId.get(idSelecionado);
            if (selecionado != null) preencherPainel(selecionado, formasPorId.get(idSelecionado));
        }
    }

    // ------------------------------------------------------------------ navegação entre abas

    /** Abas do menu lateral. Cada uma corresponde a uma "visão" que ocupa a área central do jogo. */
    private enum Aba { MAPA, ESTRATEGIAS, RECURSOS }

    /**
     * Registra a visão e a opção de menu de cada aba. Para ligar a tela de recursos depois, basta incluí-la no
     * main-view.fxml (fx:include) e registrar aqui: visoes.put(Aba.RECURSOS, resourcesView).
     */
    private void configurarNavegacao() {
        visoes.put(Aba.MAPA, mapContainer);
        visoes.put(Aba.ESTRATEGIAS, strategiesView);

        opcoesMenu.put(Aba.MAPA, sideMenuMapOption);
        opcoesMenu.put(Aba.ESTRATEGIAS, sideMenuStrategiesOption);
        opcoesMenu.put(Aba.RECURSOS, sideMenuResourcesOption);

        // a tela de estratégias fica ao lado do menu lateral, que está numa camada acima dela
        StackPane.setAlignment(strategiesView, Pos.TOP_LEFT);
        StackPane.setMargin(strategiesView, new Insets(
                MARGEM_PAINEIS,
                MARGEM_PAINEIS,
                MARGEM_PAINEIS,
                MARGEM_PAINEIS + LARGURA_MENU_LATERAL + MARGEM_PAINEIS));

        abrirAba(Aba.MAPA);
    }

    /** Mostra a visão da aba e esconde as demais; as telas continuam criadas, então o mapa preserva zoom e seleção. */
    private void abrirAba(Aba aba) {
        if (!visoes.containsKey(aba)) {
            System.out.println("A aba " + aba + " ainda não foi implementada.");
            return;
        }

        visoes.forEach((outra, visao) -> definirPainelVisivel(visao, outra == aba));
        opcoesMenu.forEach((outra, opcao) -> EstiloUtil.definirClasse(opcao, "menu-option-active", outra == aba));

        // painéis que só fazem sentido sobre o mapa
        boolean noMapa = aba == Aba.MAPA;
        definirPainelVisivel(newsPanel, noMapa);
        definirPainelVisivel(countryPanel, noMapa && mapa.getPaisSelecionado() != null);

        if (aba == Aba.ESTRATEGIAS) {
            strategiesViewController.aoExibir();
        }
    }

    @FXML
    protected void onMapaButtonClicked() {
        abrirAba(Aba.MAPA);
    }

    @FXML
    protected void onEstrategiasButtonClicked() {
        abrirAba(Aba.ESTRATEGIAS);
    }

    @FXML
    protected void onRecursosButtonClicked() {
        abrirAba(Aba.RECURSOS);
    }

}

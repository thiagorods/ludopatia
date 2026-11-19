package com.ludopatia.game.controller;

import com.almasb.fxgl.dsl.FXGL;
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
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

    private final Map<Aba, Node> visoes = new EnumMap<>(Aba.class);
    private final Map<Aba, Node> opcoesMenu = new EnumMap<>(Aba.class);

    private final String nomeEmpresa = FXGL.gets("nomeEmpresa");

    @FXML
    private void initialize() {
        dicaDescricao.setWrapText(true);
        dicaDescricao.setMaxWidth(320);
        Tooltip.install(countryDescription, dicaDescricao);

        carregarPaises();
        construirMapa();

        /* Vinculando elementos do cabeçalho com variáveis de estado da partida */
        totalInfluenceNumber.textProperty().bind(FXGL.getip("valorInfluencia").asString());

        configurarNavegacao();
    }

    // ------------------------------------------------------------------ exibição
    public void aoExibir() {
        if (SessaoPartida.obterPartidaConfig().idPaisInicial() == -1) {
            System.out.println("Escolha o país onde " + nomeEmpresa + " deve iniciar!");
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

        EstadoPartida estadoPartida = SessaoPartida.obterEstadoPartida();
        PartidaPais paisDadosDinamicos = null;
        if (estadoPartida != null) {
            paisDadosDinamicos = estadoPartida.getPaises().get(pais.getId()-1); // -1 pois é o índice da lista
        }
        limparDadosDinamicos(paisDadosDinamicos);
        countryFlag.setImage(carregarBandeira(forma == null ? null : forma.bandeira));
        countryFlag.getStyleClass().clear();
        countryFlag.setStyle("country-flag");
    }

    private static String formatarAtributo(int valor) {
        return valor + " · " + FaixaAtributo.rotulo(valor);
    }

    /** Ponto de ligação futuro: quando existir PaisEstado, preencher aqui os valores da partida. */
    private void limparDadosDinamicos(PartidaPais pais) {
        if (pais == null) {
            for (Label label : new Label[]{dynNaoExpostos, dynExpostos, dynJogadores, dynRecorrentes,
                    dynEmRisco, dynRecuperados, dynFalencia}) {
                label.setText(SEM_DADO);
            }
        } else {
            dynNaoExpostos.setText(Long.toString(pais.getNumNaoExpostos()));
            dynExpostos.setText(Long.toString(pais.getNumExpostos()));
            dynJogadores.setText(Long.toString(pais.getNumJogadores()));
            dynRecuperados.setText(Long.toString(pais.getNumRecuperados()));
            dynRecorrentes.setText(Long.toString(pais.getNumJogadoresRecorrentes()));
            dynEmRisco.setText(Long.toString(pais.getNumJogadoresEmRisco()));
            //dynFalencia.setText(Long.toString(pais.getNumEmFalencia()));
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

        String textoConfirmacao =
                "Iniciar em " + paisSelecionado.getNome() + "?";

        FXGL.getDialogService().showConfirmationBox(
                textoConfirmacao,
                confirmou -> {
                    if (!confirmou) {
                        return;
                    }

                    try {
                        // Só altera o estado do FXGL depois que a criação no banco
                        // terminar com sucesso. Assim, uma falha permite tentar de novo.
                        EstadoPartida estado = new PartidaService().criarPartida(
                                nomeEmpresa,
                                idPaisSelecionado
                        );

                        SessaoPartida.definirEstadoPartidaAtual(estado);

                        FXGL.set("idPaisInicial", estado.getPartida().getIdPaisInicial());
                        FXGL.set("valorCiclo", estado.getPartida().getCiclo());
                        FXGL.set("valorInfluencia", estado.getPartida().getValorInfluencia());
                        FXGL.set("numNaoExpostos", estado.getPaises().get(idPaisSelecionado).getNumNaoExpostos());

                        mapa.definirAtivo(idPaisSelecionado, true);
                        mapa.definirIntensidade(idPaisSelecionado, 0.1);

                        /* Fazer com que os atributos dinâmicos do país inicial reflitam a inserção em
                         * PartidaPais, no banco de dados*/

                        /* Próxima etapa: iniciar o motor de simulação com a partida. */

                    } catch (SQLException e) {
                        System.err.println(
                                "Não foi possível iniciar a partida. Verifique o banco de dados e tente novamente."
                        );
                        e.printStackTrace();
                    }
                }
        );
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

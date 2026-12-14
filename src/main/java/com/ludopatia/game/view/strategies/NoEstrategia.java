package com.ludopatia.game.view.strategies;

import com.ludopatia.game.infrastructure.model.entities.Estrategia;
import com.ludopatia.game.utils.EstiloUtil;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Polygon;
import javafx.scene.text.TextAlignment;

import java.util.Objects;

/**
 * Um hexágono da árvore de estratégias: ícone, título e custo. A aparência de cada estado
 * (adquirida, disponível, bloqueada) vem do CSS (strategies-view.css), pelas classes abaixo.
 */
public final class NoEstrategia extends StackPane {

    public enum Estado {
        ATIVA("strategy-node-active", "Adquirida"),
        DISPONIVEL("strategy-node-available", "Disponível"),
        BLOQUEADA("strategy-node-locked", "Bloqueada");

        private final String classeCss;
        private final String rotulo;

        Estado(String classeCss, String rotulo) {
            this.classeCss = classeCss;
            this.rotulo = rotulo;
        }
    }

    private final Estrategia estrategia;
    private final Tooltip dica = new Tooltip();
    private Estado estado;

    public NoEstrategia(Estrategia estrategia, double largura, double altura, Node icone) {
        this.estrategia = Objects.requireNonNull(estrategia);

        getStyleClass().addAll("strategy-node", "strategy-type-" + estrategia.getIdTipo());
        setPrefSize(largura, altura);
        setMinSize(largura, altura);
        setMaxSize(largura, altura);
        setPickOnBounds(true);                  // toda a área do nó recebe o mouse
        setCursor(Cursor.HAND);

        Polygon hexagono = new Polygon(
                largura * 0.25, 0,
                largura * 0.75, 0,
                largura, altura / 2,
                largura * 0.75, altura,
                largura * 0.25, altura,
                0, altura / 2);
        hexagono.getStyleClass().add("strategy-hex");
        hexagono.setMouseTransparent(true);

        Label titulo = new Label(estrategia.getTitulo());
        titulo.getStyleClass().add("strategy-node-title");
        titulo.setWrapText(true);
        titulo.setTextAlignment(TextAlignment.CENTER);
        titulo.setAlignment(Pos.CENTER);
        titulo.setMaxWidth(largura * 0.70);

        Label custo = new Label("★ " + estrategia.getCustoInfluencia());
        custo.getStyleClass().add("strategy-node-cost");

        VBox conteudo = new VBox(1, icone, titulo, custo);
        conteudo.setAlignment(Pos.CENTER);
        conteudo.setMouseTransparent(true);     // o clique vai para o próprio nó

        getChildren().addAll(hexagono, conteudo);

        dica.setWrapText(true);
        dica.setMaxWidth(300);
        Tooltip.install(this, dica);

        definirEstado(Estado.BLOQUEADA);
    }

    public Estrategia getEstrategia() {
        return estrategia;
    }

    public Estado getEstado() {
        return estado;
    }

    public void definirEstado(Estado novo) {
        this.estado = Objects.requireNonNull(novo);
        for (Estado e : Estado.values()) {
            EstiloUtil.definirClasse(this, e.classeCss, e == novo);
        }
        dica.setText(montarDica());
    }

    private String montarDica() {
        StringBuilder sb = new StringBuilder(estrategia.getTitulo()).append("\n")
                .append(estrategia.getDescricao()).append("\n");

        sb.append("\nEfeito simulado pelo motor atual; valores individuais ainda não integrados.\n");

        return sb.append("\nCusto: ").append(estrategia.getCustoInfluencia()).append(" de Influência")
                .append("\nSituação: ").append(estado.rotulo).toString();
    }

}

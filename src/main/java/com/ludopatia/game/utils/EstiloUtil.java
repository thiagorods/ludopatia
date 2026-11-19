package com.ludopatia.game.utils;

import javafx.scene.Node;

/** Pequenos auxiliares para classes CSS, para não repetir a mesma lógica nos controllers. */
public final class EstiloUtil {

    private EstiloUtil() {
    }

    /** Liga ou desliga uma classe CSS sem duplicá-la (o {@code add} puro empilha repetições). */
    public static void definirClasse(Node no, String classe, boolean ativa) {
        if (ativa) {
            if (!no.getStyleClass().contains(classe)) {
                no.getStyleClass().add(classe);
            }
        } else {
            no.getStyleClass().remove(classe);
        }
    }
}

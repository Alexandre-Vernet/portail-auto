package com.avernet.portailauto;

import androidx.annotation.DrawableRes;

/**
 * États visuels du bouton, partagés entre l'écran voiture et l'écran téléphone
 * pour garder exactement la même présentation des deux côtés.
 */
public enum GateState {
    IDLE(R.drawable.ic_state_idle),
    LOADING(R.drawable.ic_state_idle),
    SUCCESS(R.drawable.ic_state_success),
    ERROR(R.drawable.ic_state_error);

    /** Durée d'affichage du résultat (succès / échec) avant retour à l'état normal. */
    public static final long RESULT_DISPLAY_MILLIS = 5_000L;

    @DrawableRes
    public final int iconRes;

    GateState(@DrawableRes int iconRes) {
        this.iconRes = iconRes;
    }
}

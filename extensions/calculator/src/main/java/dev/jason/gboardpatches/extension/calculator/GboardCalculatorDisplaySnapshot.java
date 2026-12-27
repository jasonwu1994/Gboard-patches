package dev.jason.gboardpatches.extension.calculator;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;

import java.lang.ref.WeakReference;

/** Editor identity and current replacement span for a visible calculator row. */
final class GboardCalculatorDisplaySnapshot {
    private final WeakReference<InputMethodService> service;
    private final WeakReference<FrameLayout> host;
    private final WeakReference<InputConnection> connection;
    private final long sessionGeneration;
    private GboardCalculatorSuggestion.Candidate candidate;

    GboardCalculatorDisplaySnapshot(InputMethodService service, FrameLayout host,
            InputConnection connection, long sessionGeneration,
            GboardCalculatorSuggestion.Candidate candidate) {
        this.service = new WeakReference<>(service);
        this.host = new WeakReference<>(host);
        this.connection = new WeakReference<>(connection);
        this.sessionGeneration = sessionGeneration;
        this.candidate = candidate;
    }

    boolean matchesCurrent(InputMethodService currentService, View currentView,
            InputConnection currentConnection, long currentGeneration) {
        return currentService != null
                && service.get() == currentService
                && host.get() == currentView
                && currentConnection != null
                && connection.get() == currentConnection
                && sessionGeneration == currentGeneration;
    }

    boolean reuseLabels(GboardCalculatorSuggestion.Candidate next) {
        if (!sameLabels(next)) return false;
        // An equals sign or a space can change the replacement span without changing the row.
        candidate = next;
        return true;
    }

    boolean matchesCandidate(GboardCalculatorSuggestion.Candidate next) {
        return sameLabels(next)
                && candidate.getDeleteBeforeCursorCount() == next.getDeleteBeforeCursorCount();
    }

    private boolean sameLabels(GboardCalculatorSuggestion.Candidate currentCandidate) {
        return candidate != null && currentCandidate != null
                && candidate.getExpression().equals(currentCandidate.getExpression())
                && candidate.getResult().equals(currentCandidate.getResult());
    }

    InputMethodService service() {
        return service.get();
    }

    long sessionGeneration() {
        return sessionGeneration;
    }

    GboardCalculatorSuggestion.Candidate candidate() {
        return candidate;
    }
}

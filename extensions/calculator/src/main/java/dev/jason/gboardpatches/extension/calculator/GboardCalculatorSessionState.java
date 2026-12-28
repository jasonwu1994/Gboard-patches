package dev.jason.gboardpatches.extension.calculator;

/** Tracks the active editor session without depending on Android types. */
final class GboardCalculatorSessionState {
    private long generation;
    private boolean inputViewActive;
    private int cursor;

    long beginInputView() {
        generation++;
        inputViewActive = true;
        cursor = 0;
        return generation;
    }

    void updateSelection(int collapsedCursor) {
        cursor = inputViewActive ? collapsedCursor : 0;
    }

    void endInputView() {
        generation++;
        inputViewActive = false;
        cursor = 0;
    }

    int cursor() {
        return cursor;
    }

    long currentGeneration() {
        return generation;
    }

    boolean canAccept(long expectedGeneration) {
        return inputViewActive
                && cursor > 0
                && generation == expectedGeneration;
    }
}

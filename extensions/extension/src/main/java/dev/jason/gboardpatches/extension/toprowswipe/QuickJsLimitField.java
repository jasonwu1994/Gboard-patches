package dev.jason.gboardpatches.extension.toprowswipe;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.EditText;

import java.math.BigDecimal;

/** The preference and wire formats store whole bytes or milliseconds in positive ints. */
final class QuickJsLimitField extends EditText {
    private final int unit;
    private final int defaultValue;

    QuickJsLimitField(Context context, int current, int unit, int defaultValue, String hint) {
        super(context);
        this.unit = unit;
        this.defaultValue = defaultValue;
        setInputType(InputType.TYPE_CLASS_NUMBER | (unit == 1 ? 0 : InputType.TYPE_NUMBER_FLAG_DECIMAL));
        setSingleLine(true);
        setHint(hint);
        setText(display(current, unit));
    }

    static String display(int value, int unit) {
        // Imported quotas need not be exact multiples of the displayed KiB/MiB unit.
        return BigDecimal.valueOf(value).divide(BigDecimal.valueOf(unit)).stripTrailingZeros().toPlainString();
    }

    void reset() {
        setError(null);
        setText(display(defaultValue, unit));
    }

    void onChange(Runnable update) {
        addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                GboardTopRowSwipeUiSafety.run("Update runtime limit warning", () -> {
                    setError(null);
                    update.run();
                });
            }
        });
    }

    private BigDecimal quantity() {
        String text = getText().toString().trim().replace(',', '.');
        if (text.indexOf('e') >= 0 || text.indexOf('E') >= 0) throw new NumberFormatException();
        return new BigDecimal(text).multiply(BigDecimal.valueOf(unit));
    }

    boolean exceedsDefault() {
        try {
            return quantity().compareTo(BigDecimal.valueOf(defaultValue)) > 0;
        } catch (NumberFormatException incomplete) {
            return false;
        }
    }

    int read(String message) {
        try {
            int value = quantity().intValueExact();
            if (value > 0) return value;
        } catch (ArithmeticException | NumberFormatException invalid) {
            // Never round or saturate a quota the user entered.
        }
        requestFocus();
        setError(message + "\n1–" + Integer.MAX_VALUE + (unit == 1 ? " ms" : " B"));
        throw new IllegalArgumentException("Invalid runtime limit");
    }
}

package dev.jason.gboardpatches.extension.calculator;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "en-mdpi")
public final class GboardCalculatorRowTest {
    private FrameLayout host;
    private ClipboardManager clipboard;
    private InputMethodService service;
    private String text = "25/12";
    private int readLimit = 256;
    private boolean switchAtBatchStart;
    private int reads;
    private int slices;
    private int writes;
    private boolean ignoreDelete;
    private boolean failRead;
    private boolean failEditor;
    private boolean switchAfterDelete;
    private EditorInfo info = new EditorInfo();

    @Before public void showKeyboard() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        clipboard = activity.getSystemService(ClipboardManager.class);
        clipboard.setPrimaryClip(ClipData.newPlainText("test", "untouched"));
        host = new FrameLayout(activity);
        activity.setContentView(host, new FrameLayout.LayoutParams(300, 600));
        View panel = new View(activity);
        host.addView(panel, new FrameLayout.LayoutParams(-1, 220, android.view.Gravity.BOTTOM));
        host.layout(0, 0, 300, 600);
        panel.layout(0, 380, 300, 600);
        InputConnection connection = new BaseInputConnection(host, true) {
            @Override public boolean beginBatchEdit() {
                if (switchAtBatchStart) info = new EditorInfo();
                return true;
            }

            @Override public CharSequence getTextBeforeCursor(int length, int flags) {
                reads++;
                if (failRead) throw new IllegalStateException("editor unavailable");
                String snapshot = text.substring(Math.max(0, text.length() - Math.min(length, readLimit)));
                return new CharSequence() {
                    public int length() { return snapshot.length(); }
                    public char charAt(int i) { return snapshot.charAt(i); }
                    public CharSequence subSequence(int start, int end) {
                        slices++;
                        return snapshot.substring(start, end);
                    }
                    public String toString() { return snapshot; }
                };
            }

            @Override public boolean deleteSurroundingText(int before, int after) {
                writes++;
                if (switchAfterDelete) info = new EditorInfo();
                if (!ignoreDelete) text = text.substring(0, text.length() - before);
                return true;
            }

            @Override public boolean commitText(CharSequence value, int position) {
                writes++;
                text += value;
                return true;
            }
        };
        service = new InputMethodService() {
            @Override public EditorInfo getCurrentInputEditorInfo() {
                if (failEditor) throw new IllegalStateException("editor closed");
                return info;
            }
            @Override public InputConnection getCurrentInputConnection() { return connection; }
        };
        GboardCalculatorRuntime.onInputViewStarted(service, true);
    }

    @After public void cleanup() {
        GboardCalculatorRuntime.onInputWindowHidden();
    }

    private void notifySelection(int position) {
        GboardCalculatorRuntime.onSelectionUpdated(service, host, position, position);
    }

    private void drainUpdates() {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }

    @Test public void skipsImpossibleSelectionsAndReadsOnlyTheLatestTextInABurst() {
        notifySelection(0);
        GboardCalculatorRuntime.onSelectionUpdated(service, null, 2, 2);
        drainUpdates();
        Assert.assertEquals(0, reads);
        for (int i = 0; i < 20; i++) notifySelection(5);
        text = "10/12";
        drainUpdates();
        Assert.assertEquals(1, reads);
        LinearLayout row = host.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertEquals("0.833333", ((TextView) row.getChildAt(1)).getText().toString());
        text = "11/12";
        notifySelection(5);
        drainUpdates();
        Assert.assertEquals(2, reads);
        LinearLayout changed = host.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertEquals("0.916667", ((TextView) changed.getChildAt(1)).getText().toString());
        notifySelection(5);
        notifySelection(0);
        drainUpdates();
        Assert.assertEquals(2, reads);
        Assert.assertNull(changed.getParent());
    }

    @Test public void pendingUpdatesNeverReadAfterSelectionOrSessionChanges() {
        notifySelection(5);
        GboardCalculatorRuntime.onSelectionUpdated(service, host, 0, 2);
        drainUpdates();
        notifySelection(5);
        GboardCalculatorRuntime.onInputWindowHidden();
        drainUpdates();
        GboardCalculatorRuntime.onInputViewStarted(service, true);
        notifySelection(5);
        GboardCalculatorRuntime.onInputViewStarted(service, false);
        notifySelection(5);
        drainUpdates();
        Assert.assertEquals(0, reads);
        Assert.assertEquals(1, host.getChildCount());
    }

    private LinearLayout update() {
        notifySelection(text.length());
        drainUpdates();
        LinearLayout row = host.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertNotNull(row);
        return row;
    }

    @Test public void dismissOnlyRemovesCurrentRowAndNeverSuppressesTheNextUpdate() {
        LinearLayout row = update();
        Assert.assertEquals(3, row.getChildCount());
        View close = row.getChildAt(2);
        Assert.assertEquals("Dismiss calculation result", close.getContentDescription());
        Assert.assertEquals(44, close.getLayoutParams().width);
        Assert.assertEquals(44, row.getLayoutParams().height);
        Assert.assertTrue(row.getLayoutParams().width <= 204);
        Assert.assertFalse(close.isLongClickable());
        Assert.assertTrue(close.performClick());
        Assert.assertNull(row.getParent());
        Assert.assertEquals(1, host.getChildCount());
        Assert.assertEquals(1, reads);
        Assert.assertEquals(0, writes);
        Assert.assertEquals("25/12", text);
        Assert.assertEquals("untouched", clipboard.getPrimaryClip().getItemAt(0).getText());

        LinearLayout next = update();
        close.performClick();
        row.getChildAt(1).performClick();
        Assert.assertSame(host, next.getParent());
        Assert.assertEquals(0, writes);
        next.getChildAt(2).performClick();
        text = "1+1";
        update().getChildAt(1).performClick();
        Assert.assertEquals("2", text);
    }

    @Test public void identicalVisibleExpressionsSkipExtractionButStillVerifyTheEditor() {
        text = "費用 1/3＝ ";
        LinearLayout row = update();
        int firstSlices = slices;
        Assert.assertSame(row, update());
        Assert.assertEquals(2, reads);
        Assert.assertEquals(firstSlices, slices);
        row.getChildAt(1).performLongClick();
        Assert.assertEquals("0.333333", clipboard.getPrimaryClip().getItemAt(0).getText());
        row.getChildAt(1).performClick();
        Assert.assertEquals(4, reads);
        Assert.assertEquals("費用 0.333333", text);
        Assert.assertEquals(2, writes);
    }

    @Test public void equalLengthChangesToIntentOrModelPrefixInvalidateVisibleResults() {
        for (String[] pair : new String[][] {{"2x3=", "2x3 "}, {"@2x3=", "A2x3="},
                {"2026/12/25=", "2026/12/25 "}, {"π=", "π "}}) {
            text = pair[0];
            LinearLayout row = update();
            text = pair[1];
            notifySelection(text.length());
            drainUpdates();
            Assert.assertNull(row.getParent());
            Assert.assertEquals(1, host.getChildCount());
        }
    }

    @Test public void unchangedLabelsKeepTheirViewsAndUseTheLatestReplacementLength() {
        text = "1/3";
        LinearLayout row = update();
        text = "1/3=";
        Assert.assertSame(row, update());
        text = "1/3= ";
        Assert.assertSame(row, update());
        row.getChildAt(0).performClick();
        Assert.assertEquals("1/3=0.333333", text);
    }

    @Test public void sameAnswerTracksPanelMovementAndDisappearsWithThePanel() {
        LinearLayout row = update();
        View panel = host.getChildAt(0);
        int initial = ((FrameLayout.LayoutParams) row.getLayoutParams()).topMargin;
        panel.setTranslationY(12);
        LinearLayout moved = update();
        Assert.assertEquals(initial + 12, ((FrameLayout.LayoutParams) moved.getLayoutParams()).topMargin);
        panel.setVisibility(View.GONE);
        notifySelection(text.length());
        drainUpdates();
        Assert.assertNull(moved.getParent());
    }

    @Test public void dismissDiscardsOnlyWorkQueuedBeforeTheClick() {
        LinearLayout row = update();
        notifySelection(text.length());
        row.getChildAt(2).performClick();
        drainUpdates();
        Assert.assertEquals(1, reads);
        Assert.assertEquals(1, host.getChildCount());
        Assert.assertNotSame(row, update());
        Assert.assertEquals(2, reads);
    }

    @Test public void rechecksTextAndSelectionBeforeWriting() {
        View answer = update().getChildAt(1);
        text = "16-8";
        answer.performClick();
        Assert.assertEquals(2, reads);
        Assert.assertEquals(0, writes);
        View equation = update().getChildAt(0);
        GboardCalculatorRuntime.onSelectionUpdated(service, host, 0, 2);
        equation.performClick();
        Assert.assertEquals(0, writes);
        Assert.assertEquals(1, host.getChildCount());
    }

    @Test public void bothTargetsCopyTheDisplayedAnswerAndReplaceOnlyTheRawSpan() {
        for (int side = 0; side < 2; side++) {
            text = "費用 2**3＝ ";
            View target = update().getChildAt(side);
            Assert.assertTrue(target.performLongClick());
            Assert.assertEquals("8", clipboard.getPrimaryClip().getItemAt(0).getText());
            Assert.assertEquals("費用 2**3＝ ", text);
            target.performClick();
            Assert.assertEquals(side == 0 ? "費用 2**3=8" : "費用 8", text);
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void narrowRowKeepsScientificAnswerVisibleBesideCloseButton() {
        text = "-1.234e-999+0";
        LinearLayout row = update();
        row.measure(View.MeasureSpec.makeMeasureSpec(204, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(44, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, 204, 44);
        TextView answer = (TextView) row.getChildAt(1);
        Assert.assertEquals("-1.234×10⁻⁹⁹⁹", answer.getText().toString());
        Assert.assertTrue(row.getChildAt(0).getWidth() >= 44);
        Assert.assertEquals(44, row.getChildAt(2).getWidth());
        Assert.assertEquals(204, row.getChildAt(2).getRight());
        float needed = answer.getPaint().measureText(answer.getText().toString());
        int available = answer.getWidth() - answer.getPaddingLeft() - answer.getPaddingRight();
        Assert.assertTrue(needed + " > " + available, needed <= available);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void longEquationStartsAtAnswerWithoutAnInFlightScroll() {
        // Advance past the platform interval that coalesces smooth scroll requests.
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1));
        text = "123456789+987654321+1000000000000";
        LinearLayout row = update();
        row.measure(View.MeasureSpec.makeMeasureSpec(204, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(44, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, 204, 44);
        HorizontalScrollView equation = (HorizontalScrollView) row.getChildAt(0);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        Assert.assertTrue(equation.getChildAt(0).getWidth() > equation.getWidth());
        Assert.assertEquals(equation.getChildAt(0).getWidth() - equation.getWidth(),
                equation.getScrollX());
    }

    @Test public void deletionCanExposeEarlierTextWhenTheLookbackIsFull() {
        String prefix = "note ".repeat(60);
        text = prefix + "2**3＝ ";
        update().getChildAt(1).performClick();
        Assert.assertEquals(prefix + "8", text);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void floatingButtonGapsCoverAndBlockNativeShortcuts() {
        host.removeAllViews();
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(host.getContext());
        keyboard.place(host, 40, 90, 210, 260);
        text = "2+3";
        LinearLayout row = update();
        int width = row.getLayoutParams().width;
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(44, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, width, 44);
        int gapX = (row.getChildAt(1).getRight() + row.getChildAt(2).getLeft()) / 2;
        Bitmap image = Bitmap.createBitmap(width, 44, Bitmap.Config.ARGB_8888);
        row.draw(new Canvas(image));
        Assert.assertEquals(255, Color.alpha(image.getPixel(gapX, 22)));
        for (int action : new int[]{android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP}) {
            var event = android.view.MotionEvent.obtain(0, 10, action, gapX, 22, 0);
            Assert.assertTrue(row.dispatchTouchEvent(event));
            event.recycle();
        }
        drainUpdates();
        Assert.assertSame(host, row.getParent());
        Assert.assertEquals(0, writes);
    }

    @Test public void floatingResultIsAboveTheSiblingOfTheInputArea() {
        FrameLayout content = (FrameLayout) host.getParent();
        host.setId(android.R.id.inputArea);
        host.getChildAt(0).setVisibility(View.INVISIBLE);
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(host.getContext());
        keyboard.place(content, 55, 80, 230, 260);
        text = "2+3";
        notifySelection(text.length());
        drainUpdates();
        LinearLayout row = content.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertNotNull(row);
        Assert.assertSame(content, row.getParent());
        row.getChildAt(1).performClick();
        Assert.assertEquals("5", text);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void floatingLongAnswerWaitsUntilAllDigitsFit() {
        host.removeAllViews();
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(host.getContext());
        keyboard.place(host, 40, 90, 144, 260);
        text = "8987+865.73883";
        LinearLayout row = update();
        Assert.assertEquals(0, row.getLayoutParams().width);
        row.getChildAt(1).performClick();
        Assert.assertEquals(0, writes);
        keyboard.header.layout(0, 0, 210, 44);
        host.getViewTreeObserver().dispatchOnPreDraw();
        Assert.assertTrue(row.getLayoutParams().width > 144);
        row.getChildAt(1).performClick();
        Assert.assertEquals("9852.73883", text);
    }

    @Test public void modeRefreshFailureRemovesOnlyStaleRow() {
        View row = new View(host.getContext());
        host.addView(row);
        int[] attempts = {0};
        GboardCalculatorRowLayout.observeMode(host, row, new View(host.getContext()), () -> true, () -> {
            attempts[0]++;
            throw new LinkageError("window changed");
        });
        host.getViewTreeObserver().dispatchOnGlobalLayout();
        drainUpdates();
        Assert.assertEquals(1, attempts[0]);
        Assert.assertNull(row.getParent());
        Assert.assertEquals(1, host.getChildCount());
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void floatingLongResultUsesSpareMargins() {
        host.removeAllViews();
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(host.getContext());
        keyboard.place(host, 40, 90, 210, 260);
        text = "8987+865.73883";
        LinearLayout row = update();
        int width = row.getLayoutParams().width;
        Assert.assertTrue(width <= 210);
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(44, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, width, 44);
        TextView answer = (TextView) row.getChildAt(1);
        Assert.assertEquals("9852.73883", answer.getText().toString());
        float needed = answer.getPaint().measureText(answer.getText().toString());
        int actual = answer.getWidth() - answer.getPaddingLeft() - answer.getPaddingRight();
        Assert.assertTrue(needed + " > " + actual + ", row=" + width, needed <= actual);
        Assert.assertTrue(row.getChildAt(0).getWidth() >= 44);
    }

    @Test public void floatingRowSurvivesGapBeforeDockedKeyboardIsReady() {
        FrameLayout content = (FrameLayout) host.getParent();
        View docked = host.getChildAt(0);
        docked.setVisibility(View.INVISIBLE);
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(host.getContext());
        keyboard.place(content, 30, 70, 210, 260);
        text = "2+3";
        notifySelection(text.length());
        drainUpdates();
        LinearLayout old = content.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertNotNull(old);
        content.removeView(keyboard);
        content.getViewTreeObserver().dispatchOnGlobalLayout();
        content.getViewTreeObserver().dispatchOnPreDraw();
        drainUpdates();
        Assert.assertFalse(old.isShown());
        old.getChildAt(1).performClick();
        Assert.assertEquals(0, writes);
        docked.setVisibility(View.VISIBLE);
        content.getViewTreeObserver().dispatchOnGlobalLayout();
        drainUpdates();
        LinearLayout replacement = host.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertNotNull(replacement);
        Assert.assertNull(old.getParent());
        replacement.getChildAt(1).performClick();
        Assert.assertEquals("5", text);
    }

    @Test public void floatingRowWaitsForUsableWidthAndFollowsReplacementWithoutSelection() {
        FrameLayout content = (FrameLayout) host.getParent();
        host.getChildAt(0).setVisibility(View.INVISIBLE);
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(host.getContext());
        keyboard.place(content, 30, 70, 120, 260);
        text = "2+3";
        notifySelection(text.length());
        drainUpdates();
        keyboard.header.layout(0, 0, 210, 44);
        content.getViewTreeObserver().dispatchOnPreDraw();
        LinearLayout row = content.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertNotNull(row);
        Assert.assertTrue(row.getLayoutParams().width >= 144);
        content.removeView(keyboard);
        host.getChildAt(0).setVisibility(View.VISIBLE);
        content.getViewTreeObserver().dispatchOnGlobalLayout();
        content.getViewTreeObserver().dispatchOnPreDraw();
        drainUpdates();
        LinearLayout docked = host.findViewWithTag(GboardCalculatorSuggestionView.SUGGESTION_TAG);
        Assert.assertNotNull(docked);
        Assert.assertNull(row.getParent());
        docked.getChildAt(1).performClick();
        Assert.assertEquals("5", text);
    }

    @Test public void floatingResultFollowsHeaderBelowExtraRowAndSupportsNarrowWidths() {
        host.removeAllViews();
        var keyboard = new dev.jason.gboardpatches.extension.fixtures.FloatingKeyboardFixture(host.getContext());
        keyboard.place(host, 40, 90, 210, 260);
        keyboard.header.layout(0, 36, 210, 80);
        text = "2+3";
        LinearLayout row = update();
        Assert.assertEquals(126, row.getTranslationY(), 0f);
        Assert.assertTrue(row.getLayoutParams().width >= 144);
        Assert.assertTrue(row.getTranslationX() >= 40);
        Assert.assertTrue(row.getTranslationX() + row.getLayoutParams().width <= 250);
        keyboard.setTranslationX(-30);
        keyboard.header.layout(0, 0, 180, 38);
        host.getViewTreeObserver().dispatchOnPreDraw();
        Assert.assertEquals(90, row.getTranslationY(), 0f);
        Assert.assertEquals(38, row.getLayoutParams().height);
        Assert.assertTrue(row.getTranslationX() + row.getLayoutParams().width <= 190);
        row.getChildAt(1).performClick();
        Assert.assertEquals("5", text);
    }

    @Test public void rowAlignsWithTheNativeHeaderWithoutCastingShadows() {
        LinearLayout row = update();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) row.getLayoutParams();
        Assert.assertEquals(host.getChildAt(0).getTop(), params.topMargin);
        Assert.assertEquals(44, params.height);
        Assert.assertNull(row.getOutlineProvider());
        for (int i = 0; i < row.getChildCount(); i++) {
            Assert.assertEquals(0f, row.getChildAt(i).getZ(), 0f);
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void insetBackgroundKeepsFullHeightTapTargetsAndTextArea() {
        text = "2**3";
        LinearLayout row = update();
        row.measure(View.MeasureSpec.makeMeasureSpec(204, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(44, View.MeasureSpec.EXACTLY));
        row.layout(0, 0, 204, 44);
        for (int i = 0; i < 3; i++) {
            View target = row.getChildAt(i);
            Assert.assertEquals(44, target.getHeight());
            Assert.assertTrue(target.isClickable());
            Assert.assertEquals(0, target.getPaddingTop() + target.getPaddingBottom());
            Bitmap background = Bitmap.createBitmap(target.getWidth(), 44, Bitmap.Config.ARGB_8888);
            target.getBackground().setBounds(0, 0, target.getWidth(), 44);
            target.getBackground().draw(new Canvas(background));
            // A gently rounded rectangle leaves its very corner clear, unlike a square,
            // but fills the top edge well before the midpoint of a 40dp pill.
            Assert.assertEquals(0, Color.alpha(background.getPixel(0, 2)));
            Assert.assertEquals(255, Color.alpha(background.getPixel(11, 2)));
            for (int y = 0; y < 44; y++) {
                int alpha = Color.alpha(background.getPixel(target.getWidth() / 2, y));
                Assert.assertEquals("target " + i + ", y=" + y, y < 2 || y >= 42 ? 0 : 255, alpha);
            }
        }
        HorizontalScrollView equation = (HorizontalScrollView) row.getChildAt(0);
        Assert.assertEquals(17f, ((TextView) equation.getChildAt(0)).getTextSize(), 0.01f);
        Assert.assertEquals(18f, ((TextView) row.getChildAt(1)).getTextSize(), 0.01f);
    }

    @Test public void ignoredRemoteDeleteNeverAppendsAnAnswer() {
        ignoreDelete = true;
        update().getChildAt(1).performClick();
        Assert.assertEquals("25/12", text);
        Assert.assertEquals(1, writes);
    }

    @Test public void editorChangeDuringDeletionStopsCommit() {
        switchAfterDelete = true;
        update().getChildAt(1).performClick();
        Assert.assertEquals(1, writes);
    }

    @Test public void failedReadOrFailedRestartRetiresThePreviousRow() {
        LinearLayout row = update();
        failRead = true;
        notifySelection(5);
        drainUpdates();
        Assert.assertNull(row.getParent());
        failRead = false;
        row = update();
        failEditor = true;
        GboardCalculatorRuntime.onInputViewStarted(service, true);
        failEditor = false;
        notifySelection(5);
        drainUpdates();
        Assert.assertNull(row.getParent());
        Assert.assertEquals(1, host.getChildCount());
        Assert.assertEquals(0, writes);
    }

    @Test public void oldEditorCannotWriteOrCopyEvenBeforeTheNextRefresh() {
        LinearLayout row = update();
        info = new EditorInfo();
        row.getChildAt(1).performLongClick();
        row.getChildAt(0).performClick();
        Assert.assertEquals("untouched", clipboard.getPrimaryClip().getItemAt(0).getText());
        Assert.assertEquals(0, writes);
    }

    @Test public void passwordsNeverReachTheCalculatorEvenWithInputFlags() {
        for (int type : new int[] {
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD}) {
            info.inputType = type | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            GboardCalculatorRuntime.onInputViewStarted(service, true);
            notifySelection(text.length());
            drainUpdates();
            Assert.assertEquals(0, reads);
            Assert.assertEquals(1, host.getChildCount());
        }
        info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI;
        GboardCalculatorRuntime.onInputViewStarted(service, true);
        update();
    }

    @Test public void passwordTransitionBlocksQueuedReadsCopyAndDelete() {
        LinearLayout row = update();
        notifySelection(text.length());
        info.inputType = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        row.getChildAt(1).performLongClick();
        row.getChildAt(0).performClick();
        drainUpdates();
        Assert.assertEquals(1, reads);
        Assert.assertEquals(0, writes);
        Assert.assertEquals("untouched", clipboard.getPrimaryClip().getItemAt(0).getText());
        Assert.assertNull(row.getParent());
    }

    @Test public void switchingEditorAtBatchStartCannotDeleteText() {
        switchAtBatchStart = true;
        update().getChildAt(1).performClick();
        Assert.assertEquals(0, writes);
        Assert.assertEquals("25/12", text);
    }

    @Test public void cappedReadCanRevealEarlierTextOnlyAfterConfirmedDeletion() {
        readLimit = 8;
        text = "abcdefghi 1+1";
        ignoreDelete = true;
        update().getChildAt(1).performClick();
        Assert.assertEquals("abcdefghi 1+1", text);
        ignoreDelete = false;
        update().getChildAt(1).performClick();
        Assert.assertEquals("abcdefghi 2", text);
    }

    @Test public void truncatedExpressionCannotDeleteOnlyItsVisibleTail() {
        readLimit = 3;
        text = "123+4";
        notifySelection(text.length());
        drainUpdates();
        Assert.assertEquals(1, host.getChildCount());
        Assert.assertEquals(0, writes);
    }

    @Test public void failedPlacementRemovesPartiallyAddedRow() {
        FrameLayout broken = new FrameLayout(host.getContext()) {
            @Override public void addView(View child, int index, android.view.ViewGroup.LayoutParams params) {
                super.addView(child, index, params);
                if (child instanceof LinearLayout) {
                    throw new IllegalStateException("host unavailable");
                }
            }
        };
        host.addView(broken, new FrameLayout.LayoutParams(300, 600));
        broken.layout(0, 0, 300, 600);
        View panel = new View(host.getContext());
        broken.addView(panel, new FrameLayout.LayoutParams(-1, 220, android.view.Gravity.BOTTOM));
        panel.layout(0, 380, 300, 600);
        GboardCalculatorRuntime.onSelectionUpdated(service, broken, 5, 5);
        drainUpdates();
        Assert.assertEquals(1, broken.getChildCount());
        Assert.assertSame(panel, broken.getChildAt(0));
    }

    @Test public void oldHostCannotDismissTheNextHostsPendingRefresh() {
        LinearLayout old = update();
        FrameLayout next = new FrameLayout(host.getContext());
        host.addView(next, new FrameLayout.LayoutParams(300, 600));
        next.layout(0, 0, 300, 600);
        View panel = new View(host.getContext());
        next.addView(panel, new FrameLayout.LayoutParams(-1, 220, android.view.Gravity.BOTTOM));
        panel.layout(0, 380, 300, 600);
        GboardCalculatorRuntime.onSelectionUpdated(service, next, 5, 5);
        old.getChildAt(2).performClick();
        drainUpdates();
        Assert.assertNull(old.getParent());
        Assert.assertEquals(2, next.getChildCount());
        Assert.assertEquals(2, reads);
    }
}

package dev.jason.gboardpatches.extension.toprowswipe;

import org.junit.Assert;
import org.junit.Test;

public final class GboardQuickJsWrapScriptTest {

    @Test
    public void wrapScriptDefinesContextAndEditorInfoSafely() {
        String wrapped = GboardQuickJsFeature.wrapScript("return context.input;", "hello");
        Assert.assertNotNull(wrapped);
        Assert.assertTrue(wrapped.contains("var editorInfo = _safeEditorInfo;"));
        Assert.assertTrue(wrapped.contains("var context = {"));
        Assert.assertTrue(wrapped.contains("editorInfo: _safeEditorInfo"));
        Assert.assertTrue(wrapped.contains("return (function(input, context){"));
    }

    @Test
    public void wrapScriptWithGlobalJsDefinesContextAndEditorInfoSafely() {
        String wrapped = GboardQuickJsFeature.wrapScript("return context.input;", "hello", "var myGlobal = 1;");
        Assert.assertNotNull(wrapped);
        Assert.assertTrue(wrapped.contains("var myGlobal = 1;"));
        Assert.assertTrue(wrapped.contains("var editorInfo = _safeEditorInfo;"));
        Assert.assertTrue(wrapped.contains("var context = {"));
    }
}

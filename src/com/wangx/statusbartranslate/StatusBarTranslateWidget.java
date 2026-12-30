package com.wangx.statusbartranslate;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.event.SelectionEvent;
import com.intellij.openapi.editor.event.SelectionListener;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.popup.Balloon;
import com.intellij.openapi.ui.popup.JBPopupFactory;
import com.intellij.openapi.wm.StatusBar;
import com.intellij.openapi.wm.StatusBarWidget;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.util.Consumer;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.Component;
import java.awt.Point;
import java.awt.event.MouseEvent;

public final class StatusBarTranslateWidget implements StatusBarWidget, StatusBarWidget.TextPresentation {

    private final Project project;
    private volatile StatusBar statusBar;
    private volatile String currentText = "";
    private volatile String currentTooltip = "双击或划选英文单词/标识符，底部状态栏即时显示中文释义";
    private volatile String lastSelectedRaw = null;

    public StatusBarTranslateWidget(@NotNull Project project) {
        this.project = project;
    }

    @Override
    public @NonNls @NotNull String ID() {
        return StatusBarTranslateWidgetFactory.WIDGET_ID;
    }

    @Override
    public @NotNull WidgetPresentation getPresentation() {
        return this;
    }

    @Override
    public void install(@NotNull StatusBar statusBar) {
        this.statusBar = statusBar;

        DictionaryService.getInstance().ensureLoadedAsync(() -> {
            String pending = lastSelectedRaw;
            if (pending != null) {
                updateTranslation(pending);
            }
        });

        EditorFactory.getInstance().getEventMulticaster().addSelectionListener(new SelectionListener() {
            @Override
            public void selectionChanged(@NotNull SelectionEvent e) {
                Editor editor = e.getEditor();
                Project editorProject = editor.getProject();
                if (editorProject != null && !editorProject.equals(project)) {
                    return;
                }
                String selected = editor.getSelectionModel().getSelectedText();
                if (selected == null || selected.trim().isEmpty()) {
                    lastSelectedRaw = null;
                    clearTranslation();
                    return;
                }
                lastSelectedRaw = selected;
                updateTranslation(selected);
            }
        }, this);
    }

    private void clearTranslation() {
        if (currentText.isEmpty()) {
            return;
        }
        currentText = "";
        currentTooltip = "双击或划选英文单词/标识符，底部状态栏即时显示中文释义";
        refreshWidget();
    }

    private void updateTranslation(@NotNull String selected) {
        DictionaryService.TranslationResult result = DictionaryService.getInstance().translate(selected);
        if (result == null) {
            clearTranslation();
            return;
        }
        currentText = result.statusText;
        currentTooltip = result.tooltipHtml;
        refreshWidget();
    }

    private void refreshWidget() {
        StatusBar bar = this.statusBar;
        if (bar != null) {
            ApplicationManager.getApplication().invokeLater(() -> {
                if (!project.isDisposed()) {
                    bar.updateWidget(ID());
                }
            });
        }
    }

    @Override
    public @NotNull String getText() {
        return currentText;
    }

    @Override
    public float getAlignment() {
        return Component.LEFT_ALIGNMENT;
    }

    @Override
    public @Nullable String getTooltipText() {
        return currentTooltip;
    }

    @Override
    public @Nullable Consumer<MouseEvent> getClickConsumer() {
        return mouseEvent -> {
            String html = currentTooltip;
            if (html == null || html.isEmpty() || currentText.isEmpty()) {
                return;
            }
            Balloon balloon = JBPopupFactory.getInstance()
                    .createHtmlTextBalloonBuilder(html, null, null, null)
                    .setHideOnClickOutside(true)
                    .setHideOnKeyOutside(true)
                    .createBalloon();
            Component comp = mouseEvent.getComponent();
            if (comp != null) {
                balloon.show(new RelativePoint(comp, new Point(mouseEvent.getX(), 0)), Balloon.Position.above);
            }
        };
    }

    @Override
    public void dispose() {
        this.statusBar = null;
    }
}

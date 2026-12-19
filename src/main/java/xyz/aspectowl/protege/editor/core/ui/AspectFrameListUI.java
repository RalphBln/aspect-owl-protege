package xyz.aspectowl.protege.editor.core.ui;

import org.protege.editor.owl.ui.frame.OWLFrameSectionRow;
import org.protege.editor.owl.ui.framelist.OWLFrameList;
import xyz.aspectowl.protege.editorkit.AspectOWLEditorKit;

import javax.swing.*;
import javax.swing.event.MouseInputAdapter;
import javax.swing.event.MouseInputListener;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;

/**
 * Retain the frame list, its model, and Protégé's selection, layout and editing
 * behavior. MList reserves the right inset of the renderer for its own buttons.
 * Reserve one more slot immediately to their left.
 */
public final class AspectFrameListUI<R> extends OWLFrameList<R>.OWLFrameListUI {
    private final OWLFrameList<R> frame;
    private final AspectOWLEditorKit kit;

    public AspectFrameListUI(OWLFrameList<R> frame, AspectOWLEditorKit kit) {
        frame.super();
        this.frame = frame;
        this.kit = kit;
    }

    private AspectButton button(Object value, Rectangle bounds, Component renderer) {
        if (!(value instanceof OWLFrameSectionRow<?, ?, ?> row) || row.getAxiom() == null) {
            return null;
        }
        var button = AspectButton.create(kit, row.getOntology(), row.getAxiom());
        int inset = renderer instanceof JComponent c ? c.getInsets().right : 0;
        button.setSize(frame.getButtonDimension());
        button.setLocation(bounds.x + bounds.width - inset - frame.getButtonDimension(), bounds.y + 1);
        return button;
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    protected void paintCell(Graphics g, int index, Rectangle bounds, ListCellRenderer renderer,
                             ListModel model, ListSelectionModel selection, int leadIndex) {
        Object value = model.getElementAt(index);
        var cell = renderer.getListCellRendererComponent(frame, value, index,
                selection.isSelectedIndex(index), frame.hasFocus() && index == leadIndex);
        var button = button(value, bounds, cell);
        if (button != null && cell instanceof JComponent component) {
            component.setBorder(BorderFactory.createCompoundBorder(component.getBorder(),
                    BorderFactory.createEmptyBorder(0, 0, 0, frame.getButtonDimension() + 2)));
        }
        rendererPane.paintComponent(g, cell, frame, bounds.x, bounds.y, bounds.width, bounds.height, true);
        if (button != null) {
            var area = button.getBounds();
            Point mouse = frame.getMousePosition();
            button.paint((Graphics2D) g, mouse != null && area.contains(mouse));
        }
    }

    @SuppressWarnings("unchecked")
    private AspectButton buttonAt(MouseEvent event) {
        int index = frame.locationToIndex(event.getPoint());
        if (index < 0 || !SwingUtilities.isLeftMouseButton(event)) {
            return null;
        }
        Rectangle bounds = frame.getCellBounds(index, index);
        if (bounds == null || !bounds.contains(event.getPoint())) {
            return null;
        }
        Object value = frame.getModel().getElementAt(index);
        Component cell = frame.getCellRenderer().getListCellRendererComponent(frame, value, index,
                frame.isSelectedIndex(index), frame.hasFocus() && index == frame.getLeadSelectionIndex());
        var button = button(value, bounds, cell);
        return button != null && button.getBounds().contains(event.getPoint()) ? button : null;
    }

    @Override
    protected MouseInputListener createMouseInputListener() {
        var original = super.createMouseInputListener();
        return new MouseInputAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                var button = buttonAt(e);
                if (button == null) {
                    original.mouseReleased(e);
                } else {
                    button.getActionListener().actionPerformed(new ActionEvent(button, ActionEvent.ACTION_PERFORMED, "Aspects"));
                    frame.repaint();
                }
            }

            @Override public void mousePressed(MouseEvent e) { original.mousePressed(e); }
            @Override public void mouseDragged(MouseEvent e) { original.mouseDragged(e); }
            @Override public void mouseMoved(MouseEvent e) { original.mouseMoved(e); }
            @Override public void mouseClicked(MouseEvent e) { original.mouseClicked(e); }
            @Override public void mouseEntered(MouseEvent e) { original.mouseEntered(e); }
            @Override public void mouseExited(MouseEvent e) { original.mouseExited(e); }
        };
    }
}

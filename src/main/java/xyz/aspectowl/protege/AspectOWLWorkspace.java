package xyz.aspectowl.protege;

import org.protege.editor.owl.ui.framelist.OWLFrameList;
import org.protege.editor.owl.ui.tree.OWLObjectTreeCellRenderer;
import org.protege.editor.owl.ui.view.dataproperty.OWLDataPropertyCharacteristicsViewComponent;
import org.protege.editor.owl.ui.view.objectproperty.OWLObjectPropertyCharacteristicsViewComponent;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.search.EntitySearcher;
import xyz.aspectowl.protege.editor.core.ui.AspectFrameListUI;
import xyz.aspectowl.protege.editor.core.ui.PropertyAspectButton;
import xyz.aspectowl.protege.editor.core.ui.renderer.AspectOWLIconProviderImpl;
import xyz.aspectowl.protege.editorkit.AspectOWLEditorKit;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.util.IdentityHashMap;
import java.util.Map;

/** Install UI delegates only in this kit's workspace, including tabs opened later. */
public final class AspectOWLWorkspace extends ContainerAdapter {
    private final AspectOWLEditorKit kit;
    private final AspectOWLIconProviderImpl icons;
    private final Map<Component, Runnable> restorers = new IdentityHashMap<>();

    public AspectOWLWorkspace(AspectOWLEditorKit kit) {
        this.kit = kit;
        var model = kit.getModelManager();
        icons = new AspectOWLIconProviderImpl(cls -> model.getActiveOntologies().stream()
                .anyMatch(o -> EntitySearcher.isDefined(cls, o) || !o.getDisjointUnionAxioms(cls).isEmpty()),
                kit.getAspectManager(), model);
        attach(kit.getWorkspace());
    }

    @Override public void componentAdded(ContainerEvent e) { attach(e.getChild()); }
    @Override public void componentRemoved(ContainerEvent e) { detach(e.getChild()); }

    private void attach(Component component) {
        if (component instanceof CellRendererPane || restorers.containsKey(component)) {
            return;
        }
        if (component instanceof OWLFrameList<?> list) {
            var previous = list.getUI();
            list.setUI(new AspectFrameListUI<>(list, kit));
            restorers.put(list, () -> list.setUI(previous));
        } else if (component instanceof JTree tree && tree.getCellRenderer() != null
                && tree.getCellRenderer().getClass() == OWLObjectTreeCellRenderer.class) {
            var previous = tree.getCellRenderer();
            tree.setCellRenderer(new OWLObjectTreeCellRenderer(kit) {
                @Override
                protected Icon getIcon(Object value) {
                    return value instanceof OWLClassExpression cls ? icons.getIcon(cls) : super.getIcon(value);
                }
            });
            restorers.put(tree, () -> tree.setCellRenderer(previous));
        } else if (component instanceof JCheckBox box) {
            boolean data = SwingUtilities.getAncestorOfClass(OWLDataPropertyCharacteristicsViewComponent.class, box) != null;
            if (data || SwingUtilities.getAncestorOfClass(OWLObjectPropertyCharacteristicsViewComponent.class, box) != null) {
                var button = new PropertyAspectButton(box, data, kit);
                restorers.put(box, button::dispose);
            }
        } else if (component instanceof Container container) {
            container.addContainerListener(this);
            for (Component child : container.getComponents()) {
                attach(child);
            }
        }
    }

    private void detach(Component component) {
        Runnable restore = restorers.remove(component);
        if (restore != null) {
            restore.run();
        } else if (component instanceof Container container && !(component instanceof CellRendererPane)) {
            container.removeContainerListener(this);
            for (Component child : container.getComponents()) {
                detach(child);
            }
        }
    }

    public void dispose() {
        detach(kit.getWorkspace());
    }
}

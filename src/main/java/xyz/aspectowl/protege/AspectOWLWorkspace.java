package xyz.aspectowl.protege;

import org.protege.editor.owl.model.OWLWorkspace;
import org.protege.editor.owl.model.event.OWLModelManagerListener;
import org.protege.editor.owl.ui.framelist.OWLFrameList;
import org.protege.editor.owl.ui.renderer.OWLIconProvider;
import org.protege.editor.owl.ui.view.dataproperty.OWLDataPropertyCharacteristicsViewComponent;
import org.protege.editor.owl.ui.view.objectproperty.OWLObjectPropertyCharacteristicsViewComponent;
import org.semanticweb.owlapi.model.OWLOntologyChangeListener;
import org.semanticweb.owlapi.search.EntitySearcher;
import org.slf4j.LoggerFactory;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;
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
    private final OWLIconProvider originalIcons;
    private final AspectOWLIconProviderImpl icons;
    private final OWLModelManagerListener visibilityListener = event -> {
        switch (event.getType()) {
            case ACTIVE_ONTOLOGY_CHANGED, ONTOLOGY_VISIBILITY_CHANGED, ONTOLOGY_LOADED, ONTOLOGY_RELOADED ->
                    refreshIcons();
        }
    };
    private final OWLOntologyChangeListener assertionListener = changes -> {
        if (changes.stream().anyMatch(change -> change.isImportChange()
                || change.isAxiomChange() && change.getAxiom() instanceof OWLAspectAssertionAxiom)) {
            refreshIcons();
        }
    };
    private final Map<Component, Runnable> restorers = new IdentityHashMap<>();

    public AspectOWLWorkspace(AspectOWLEditorKit kit) {
        this.kit = kit;
        var model = kit.getModelManager();
        originalIcons = kit.getWorkspace().getOWLIconProvider();
        icons = new AspectOWLIconProviderImpl(originalIcons, cls -> model.getActiveOntologies().stream()
                .anyMatch(o -> EntitySearcher.isDefined(cls, o) || !o.getDisjointUnionAxioms(cls).isEmpty()));
        setIconProvider(icons);
        model.addListener(visibilityListener);
        model.addOntologyChangeListener(assertionListener);
        refreshIcons();
        attach(kit.getWorkspace());
    }

    // Protégé 5.6.6 constructs the workspace internally and exposes only a
    // getter for its provider. Keep all native renderers and their decorations.
    private void setIconProvider(OWLIconProvider provider) {
        try {
            var field = OWLWorkspace.class.getDeclaredField("iconProvider");
            if (!field.trySetAccessible()) {
                throw new IllegalAccessException(field.toString());
            }
            field.set(kit.getWorkspace(), provider);
        } catch (ReflectiveOperationException | SecurityException e) {
            // A change in the host or JVM should not prevent editing the ontology.
            LoggerFactory.getLogger(AspectOWLWorkspace.class).warn("Cannot change the workspace icon provider", e);
        }
    }

    private void refreshIcons() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refreshIcons);
        } else if (kit.getWorkspace().getOWLIconProvider() == icons) {
            icons.refresh(kit.getModelManager().getActiveOntologies());
            kit.getWorkspace().repaint();
        }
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
        kit.getModelManager().removeOntologyChangeListener(assertionListener);
        kit.getModelManager().removeListener(visibilityListener);
        if (kit.getWorkspace().getOWLIconProvider() == icons) {
            setIconProvider(originalIcons);
        }
        detach(kit.getWorkspace());
    }
}

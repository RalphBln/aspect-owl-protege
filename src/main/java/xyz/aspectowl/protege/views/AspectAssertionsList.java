package xyz.aspectowl.protege.views;

import org.protege.editor.core.ui.list.*;
import org.protege.editor.owl.OWLEditorKit;
import org.protege.editor.owl.ui.OWLClassExpressionComparator;
import org.protege.editor.owl.ui.renderer.OWLCellRenderer;
import org.semanticweb.owlapi.model.*;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;
import xyz.aspectowl.owlapi.model.OWLAspectManager;
import xyz.aspectowl.owlapi.model.impl.AspectOWLAxiomInstance;
import xyz.aspectowl.protege.editorkit.AspectOWLEditorKit;
import xyz.aspectowl.protege.editor.core.ui.AspectButton;
import xyz.aspectowl.protege.editor.core.ui.clsdescriptioneditor.AspectEditor;

import javax.swing.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

public class AspectAssertionsList extends MList {
    private final OWLAspectManager aspects;
    private final OWLEditorKit kit;
    private AspectOWLAxiomInstance root;

    private final MListSectionHeader header = new MListSectionHeader() {
        @Override public String getName() { return "Aspects"; }
        @Override public boolean canAdd() { return root != null; }
    };

    private final OWLOntologyChangeListener listener = changes -> {
        if (root != null && changes.stream().anyMatch(change -> change.getOntology().equals(root.getOntology())
                && change.isAxiomChange() && change.getAxiom() instanceof OWLAspectAssertionAxiom)) {
            SwingUtilities.invokeLater(this::refresh);
        }
    };

    public AspectAssertionsList(OWLEditorKit kit) {
        this.kit = kit;
        aspects = AspectOWLEditorKit.getAspectManager(kit);
        OWLCellRenderer renderer = new OWLCellRenderer(kit);
        renderer.setHighlightKeywords(true);
        renderer.setWrap(false);
        setCellRenderer((list, value, index, selected, focused) -> {
            if (value instanceof Item item) {
                renderer.setOntology(item.ontology);
                value = item.axiom.getAspect().asClassExpression();
            }
            return renderer.getListCellRendererComponent(list, value, index, selected, focused);
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent event) {
                if (event.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(event)) {
                    handleEdit();
                }
            }
        });
        kit.getModelManager().addOntologyChangeListener(listener);
    }

    public void setRootObject(AspectOWLAxiomInstance root) {
        this.root = root;
        refresh();
    }

    public AspectOWLAxiomInstance getRoot() {
        return root;
    }

    private void refresh() {
        List<Object> rows = new ArrayList<>();
        rows.add(header);
        if (root != null) {
            var comparator = new OWLClassExpressionComparator(kit.getModelManager());
            aspects.getAspectAssertionAxioms(root.getOntology(), root.getAxiom()).stream()
                    .sorted((a, b) -> comparator.compare(a.getAspect().asClassExpression(),
                            b.getAspect().asClassExpression()))
                    .forEach(ax -> rows.add(new Item(root.getOntology(), ax)));
        }
        setListData(rows.toArray());
        revalidate();
        repaint();
    }

    @Override
    protected void handleAdd() {
        AspectEditor.show(kit, null).ifPresent(expression -> {
            var ontology = root.getOntology();
            var target = root.getAxiom();
            var assertion = new AddAxiom(ontology, aspects.assertion(target, expression));
            if (ontology.containsAxiomIgnoreAnnotations(target)) {
                kit.getModelManager().applyChange(assertion);
            } else {
                // Inferred rows have no asserted axiom for the functional syntax
                // renderer to attach an aspect to. Ask before materializing it.
                int choice = JOptionPane.showConfirmDialog(this,
                        "To save this aspect, the inferred axiom must also be asserted in the active ontology. Add both?",
                        "Assert inferred axiom", JOptionPane.YES_NO_OPTION);
                if (choice == JOptionPane.YES_OPTION) {
                    kit.getModelManager().applyChanges(List.of(new AddAxiom(ontology, target), assertion));
                }
            }
        });
    }

    @Override
    protected List<MListButton> getListItemButtons(MListItem item) {
        var buttons = new ArrayList<>(super.getListItemButtons(item));
        if (item instanceof Item row) {
            buttons.add(0, AspectButton.create(kit, row.ontology, row.axiom));
        }
        return buttons;
    }

    public void dispose() {
        kit.getModelManager().removeOntologyChangeListener(listener);
        root = null;
    }

    private final class Item implements MListItem {
        private final OWLOntology ontology;
        private final OWLAspectAssertionAxiom axiom;

        Item(OWLOntology ontology, OWLAspectAssertionAxiom axiom) {
            this.ontology = ontology;
            this.axiom = axiom;
        }

        @Override public boolean isEditable() { return true; }
        @Override public boolean isDeleteable() { return true; }
        @Override public String getTooltip() { return "Asserted aspect"; }

        @Override
        public void handleEdit() {
            AspectEditor.show(kit, axiom).ifPresent(expression ->
                    kit.getModelManager().applyChanges(aspects.editChanges(ontology, axiom, expression)));
        }

        @Override
        public boolean handleDelete() {
            kit.getModelManager().applyChanges(aspects.deleteChanges(ontology, axiom));
            return true;
        }
    }
}

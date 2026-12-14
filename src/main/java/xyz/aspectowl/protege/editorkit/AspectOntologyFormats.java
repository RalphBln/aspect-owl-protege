package xyz.aspectowl.protege.editorkit;

import java.util.LinkedHashSet;
import java.util.Set;
import javax.swing.*;
import org.protege.editor.owl.ui.Extensions;
import org.semanticweb.owlapi.formats.*;
import org.semanticweb.owlapi.model.OWLDocumentFormat;
import org.semanticweb.owlapi.model.OWLOntology;
import xyz.aspectowl.parser.AspectOWLFunctionalSyntaxDocumentFormat;
import xyz.aspectowl.rdf.AspectOWLTrigDocumentFormat;

final class AspectOntologyFormats {
    private AspectOntologyFormats() {}

    static boolean supportsAspects(OWLDocumentFormat format) {
        // Only the functional parser and storer can round-trip nested assertions.
        return format instanceof AspectOWLFunctionalSyntaxDocumentFormat;
    }

    static Set<String> extensions(OWLDocumentFormat format) {
        if (format instanceof AspectOWLFunctionalSyntaxDocumentFormat) {
            return Set.of(".aofn");
        }
        if (format instanceof AspectOWLTrigDocumentFormat) {
            return Set.of(".trig");
        }
        return new LinkedHashSet<>(Extensions.getExtensions(format));
    }

    static OWLDocumentFormat choose(AspectOWLEditorKit kit, OWLOntology ontology) {
        var previous = ontology.getOWLOntologyManager().getOntologyFormat(ontology);
        boolean hasAspects = kit.getAspectManager().hasAspects(ontology);
        var formats = new JComboBox<>(new OWLDocumentFormat[] {
                new AspectOWLFunctionalSyntaxDocumentFormat(), new AspectOWLTrigDocumentFormat(),
                new RDFXMLDocumentFormat(), new TurtleDocumentFormat(), new OWLXMLDocumentFormat(),
                new FunctionalSyntaxDocumentFormat(), new ManchesterSyntaxDocumentFormat(),
                new OBODocumentFormat(), new LatexDocumentFormat(), new RDFJsonLDDocumentFormat()
        });
        if (previous != null && (!hasAspects || supportsAspects(previous))) {
            formats.setSelectedItem(previous);
        }
        while (JOptionPane.showConfirmDialog(kit.getWorkspace(), formats, "Select an ontology format",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            var format = (OWLDocumentFormat) formats.getSelectedItem();
            String warning = null;
            if (hasAspects && !supportsAspects(format)) {
                warning = "This format may lose aspects. Use AspectOWL functional syntax to preserve them. Save anyway?";
            } else if (format instanceof ManchesterSyntaxDocumentFormat) {
                warning = "Manchester OWL Syntax can lose GCIs and annotations of undeclared entities. Save anyway?";
            }
            if (warning != null && JOptionPane.showConfirmDialog(kit.getWorkspace(), warning,
                    "Warning", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                continue;
            }
            if (previous instanceof PrefixDocumentFormat source && format instanceof PrefixDocumentFormat target) {
                target.copyPrefixesFrom(source);
            }
            return format;
        }
        return null;
    }
}

package xyz.aspectowl.protege.editorkit;

import org.protege.editor.core.editorkit.EditorKit;
import org.protege.editor.core.ui.error.ErrorLogPanel;
import org.protege.editor.owl.OWLEditorKit;
import org.protege.editor.owl.model.OWLModelManagerImpl;
import org.protege.editor.owl.ui.UIHelper;
import org.semanticweb.owlapi.model.*;
import xyz.aspectowl.owlapi.model.OWLAspectManager;
import xyz.aspectowl.parser.AspectOWLFunctionalSyntaxDocumentFormat;
import xyz.aspectowl.protege.AspectOWLWorkspace;

import java.io.File;
import java.net.URI;
import java.util.LinkedHashSet;

/** Keep the OWLEditorKit ID so that all stock OWL views, editors and actions are available. */
public final class AspectOWLEditorKit extends OWLEditorKit {
    private AspectOWLModelManagerImpl model;
    private final AspectOWLWorkspace aspectWorkspace;
    private boolean loaded;

    public AspectOWLEditorKit(AspectOWLEditorKitFactory factory) {
        super(factory);
        aspectWorkspace = new AspectOWLWorkspace(this);
    }

    /**
     * OWLEditorKit constructs its own final model and calls this method during
     * workspace setup. Decorate that same model before the views ask for it.
     */
    @Override
    public AspectOWLModelManagerImpl getModelManager() {
        if (model == null) {
            model = new AspectOWLModelManagerImpl((OWLModelManagerImpl) super.getModelManager(), this);
        }
        return model;
    }

    public OWLAspectManager getAspectManager() {
        return getModelManager().getAspectManager();
    }

    /** View plugins may also be instantiated in a stock OWL workspace. */
    public static OWLAspectManager getAspectManager(EditorKit kit) {
        return kit instanceof AspectOWLEditorKit aspectKit ? aspectKit.getAspectManager() : new OWLAspectManager();
    }

    @Override
    public boolean hasModifiedDocument() {
        return loaded || super.hasModifiedDocument();
    }

    @Override
    public boolean handleLoadRequest() throws Exception {
        File file = OpenAspectOntologyAction.chooseFile(getWorkspace());
        return file != null && handleLoadFrom(file.toURI());
    }

    @Override
    public boolean handleLoadFrom(URI uri) throws OWLOntologyCreationException {
        getModelManager().loadOntology(uri);
        loaded = true;
        addRecent(uri);
        return true;
    }

    @Override
    public boolean handleNewRequest() throws Exception {
        if (!super.handleNewRequest()) {
            return false;
        }
        var ontology = getModelManager().getActiveOntology();
        var manager = ontology.getOWLOntologyManager();
        var format = new AspectOWLFunctionalSyntaxDocumentFormat();
        format.copyPrefixesFrom(manager.getOntologyFormat(ontology).asPrefixOWLOntologyFormat());
        manager.setOntologyFormat(ontology, format);
        return true;
    }

    @Override
    public void handleSaveAs() {
        saveAs(getModelManager().getActiveOntology());
    }

    @Override
    public void handleSave() {
        // The superclass's private Save As dialog cannot offer AspectOWL formats.
        var manager = getModelManager().getOWLOntologyManager();
        var pending = new LinkedHashSet<>(getModelManager().getDirtyOntologies());
        pending.add(getModelManager().getActiveOntology());
        for (var ontology : pending) {
            boolean needsLocation = !"file".equalsIgnoreCase(manager.getOntologyDocumentIRI(ontology).getScheme());
            boolean needsFormat = getModelManager().isDirty(ontology) && getAspectManager().hasAspects(ontology)
                    && !AspectOntologyFormats.supportsAspects(manager.getOntologyFormat(ontology));
            if ((needsLocation && (getModelManager().isDirty(ontology)
                    || ontology.equals(getModelManager().getActiveOntology())) || needsFormat) && !saveAs(ontology)) {
                return;
            }
        }
        super.handleSave();
    }

    private boolean saveAs(OWLOntology ontology) {
        var manager = ontology.getOWLOntologyManager();
        var oldFormat = manager.getOntologyFormat(ontology);
        var oldLocation = manager.getOntologyDocumentIRI(ontology);
        var format = AspectOntologyFormats.choose(this, ontology);
        if (format == null) {
            return false;
        }
        File file = new UIHelper(this).saveOWLFile("Save " + getModelManager().getRendering(ontology),
                AspectOntologyFormats.extensions(format));
        if (file == null) {
            return false;
        }
        if (!file.getName().contains(".")) {
            file = new File(file + AspectOntologyFormats.extensions(format).iterator().next());
        }
        manager.setOntologyFormat(ontology, format);
        manager.setOntologyDocumentIRI(ontology, IRI.create(file));
        try {
            getModelManager().save(ontology);
            addRecent(file.toURI());
            return true;
        } catch (OWLOntologyStorageException e) {
            manager.setOntologyDocumentIRI(ontology, oldLocation);
            manager.setOntologyFormat(ontology, oldFormat);
            ErrorLogPanel.showErrorDialog(e);
            return false;
        }
    }

    @Override
    public void dispose() {
        aspectWorkspace.dispose();
        model.detach();
        super.dispose();
    }
}

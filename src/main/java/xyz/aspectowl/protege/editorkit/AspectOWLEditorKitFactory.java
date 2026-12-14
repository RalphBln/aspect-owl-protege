package xyz.aspectowl.protege.editorkit;

import org.protege.editor.owl.OWLEditorKitFactory;

import java.net.URI;
import java.util.Locale;

public final class AspectOWLEditorKitFactory extends OWLEditorKitFactory {
    // Eclipse extension IDs are qualified by the contributing bundle's symbolic name.
    public static final String ID = "xyz.aspectowl.aspectowl-protege-plugin.AspectOWLEditorKitFactory";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public AspectOWLEditorKit createEditorKit() {
        return new AspectOWLEditorKit(this);
    }

    @Override
    public boolean canLoad(URI uri) {
        String path = uri.getPath();
        return super.canLoad(uri) || path != null && path.toLowerCase(Locale.ROOT).endsWith(".aofn");
    }
}

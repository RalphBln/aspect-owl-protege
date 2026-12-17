# AspectOWL for Protégé

The project builds two artifacts with JDK 25 and Maven. Run `mvn clean verify` from the repository root.

| Artifact | Purpose |
| --- | --- |
| `owlapi/target/aspectowl-owlapi-5.6.9.jar` | Aspect model, visitors, ontology manager, functional syntax parser and renderer for OWL API 4.5.29 |
| `protege/target/aspectowl-protege-plugin-5.6.9.jar` | Protégé 5.6.6 editor kit, including the AspectOWL library |

## Use the editor

1. Copy the plugin jar to Protégé's `plugins` directory and start Protégé with Java 25. Remove any older version of the AspectOWL plugin first. On Java 25 the Protégé 5.6.6 launcher may need the JVM option `--add-exports=java.xml/com.sun.org.apache.xml.internal.serialize=ALL-UNNAMED` to save workspace layouts.
2. Choose **File → Open AspectOWL ontology** or **File → New AspectOWL ontology**. These entries explicitly select the AspectOWL factory. Protégé 5.6.6 uses the first installed factory it finds for command-line files, which can select the standard OWL editor.
3. Click the stacked layers beside an axiom. Use **+** to add a class expression, the edit control to change it, or **×** to delete it. Each assertion has its own layers button for nested aspects. Editing an aspect preserves its descendants. Deleting it also removes its descendants.
4. Save in **OWL Functional Syntax with Aspect-Oriented Extensions** (`.aofn`) to preserve the nested assertions.

To try the editor, open `src/test/resources/syntax/deeply-nested.aofn` and select **Entities → Classes → A → B**. The **SubClass Of** row for **A** has six levels of aspects. Turquoise icons mark classes used as advice or mentioned in an advice expression in the active ontologies. In this example, **C** through **H** are turquoise, including **E** from `r some E`. **A** and **B** keep their usual color.

Protégé 5.6.6 exposes only a getter for the workspace icon provider. The editor kit installs its provider reflectively on its own workspace. If the JVM blocks that access, the editor logs a warning and keeps the default icons.

## Use the library independently

Run `mvn -f owlapi/pom.xml clean verify` to build and test just the library. Run `mvn -pl owlapi -am install` from the root to install the parent and library locally, then depend on `xyz.aspectowl:aspectowl-owlapi:5.6.9`. This module has no Protégé or OSGi dependency.

```java
import java.util.Set;
import org.semanticweb.owlapi.model.IRI;
import xyz.aspectowl.owlapi.model.impl.AspectOWLOntologyManagerImpl;
import xyz.aspectowl.parser.AspectOWLFunctionalSyntaxDocumentFormat;

void main() throws Exception {
    var manager = new AspectOWLOntologyManagerImpl();
    var ontology = manager.createOntology(IRI.create("urn:example"));
    var factory = manager.getOWLDataFactory();
    var aspects = manager.getAspectManager();

    var a = factory.getOWLClass(IRI.create("urn:example#A"));
    var b = factory.getOWLClass(IRI.create("urn:example#B"));
    var target = factory.getOWLSubClassOfAxiom(b, a);
    var context = aspects.assertion(target, factory.getOWLClass(IRI.create("urn:example#Context")));
    var nested = aspects.assertion(context, factory.getOWLObjectComplementOf(a));
    manager.addAxioms(ontology, Set.of(target, context, nested));
    manager.saveOntology(ontology, new AspectOWLFunctionalSyntaxDocumentFormat(), System.out);
}
```

Use `aspects.getAspectAssertionAxioms(ontology, target)` to read direct assertions. Pass an assertion as the target to descend one level. Apply `aspects.editChanges(...)` and `aspects.deleteChanges(...)` with `manager.applyChanges(...)` to update a subtree.

The library builds the existing grammar and syntax sources in Maven's generated-sources directory. The two legacy parser-package helpers that depend on Protégé compile in the plugin. OWL API 4 has a closed axiom type constructor and protected visitor result methods. The compatibility code is isolated in `AspectAxiomType` and `OWLAPIVisitorSupport`. It leaves the global OWL type registry and host bytecode untouched.

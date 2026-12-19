package xyz.aspectowl.owlapi.model;

import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.model.parameters.Imports;
import xyz.aspectowl.owlapi.model.impl.AspectOWLDataFactoryImpl;
import xyz.aspectowl.owlapi.model.impl.AspectOWLOntologyImpl;
import xyz.aspectowl.parser.AspectOWLFunctionalSyntaxParserFactory;
import xyz.aspectowl.renderer.AspectOWLFunctionalSyntaxStorerFactory;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Creates and queries aspects. Assertions live in the ontology's OWL indexes,
 * including during parsing (when OWL API suppresses change notifications).
 * There is no separate map keyed by mutable ontology IDs.
 */
public class OWLAspectManager {
    private final AspectOWLDataFactoryImpl factory;

    public OWLAspectManager() {
        this(new AspectOWLDataFactoryImpl());
    }

    public OWLAspectManager(AspectOWLDataFactoryImpl factory) {
        this.factory = factory;
    }

    /** Configure a fresh OWL API manager before creating or loading ontologies. */
    public void configure(OWLOntologyManager manager) {
        AspectOWLOntologyImpl.install(manager);
        manager.getOntologyParsers().add(new AspectOWLFunctionalSyntaxParserFactory(this));
        manager.getOntologyStorers().add(new AspectOWLFunctionalSyntaxStorerFactory(this));
    }

    public OWLAspect getAspect(OWLClassExpression expression, Set<OWLAnnotation> annotations) {
        return factory.getAspect(expression, annotations);
    }

    public OWLAspectAssertionAxiom getAspectAssertionAxiom(OWLOntology ontology, AspectOWLPointcut<?> pointcut,
                                                          OWLAspect aspect) {
        return factory.getAspectAssertionAxiom(pointcut, aspect);
    }

    public OWLAspectAssertionAxiom assertion(OWLAxiom target, OWLClassExpression expression) {
        return factory.getAspectAssertionAxiom(new AspectOWLJoinPointAxiomPointcut(target),
                getAspect(expression, Set.of()));
    }

    public Set<OWLAspect> getAssertedAspects(OWLOntology ontology, OWLAxiom target) {
        return assertions(ontology, target).map(OWLAspectAssertionAxiom::getAspect).collect(Collectors.toSet());
    }

    public Set<OWLAspectAssertionAxiom> getAspectAssertionAxioms(OWLOntology ontology, OWLAxiom target) {
        return assertions(ontology, target).collect(Collectors.toSet());
    }

    private Stream<OWLAspectAssertionAxiom> assertions(OWLOntology ontology, OWLAxiom target) {
        if (ontology == null || target == null || !hasAspects(ontology)) {
            return Stream.empty();
        }
        var pointcut = new AspectOWLJoinPointAxiomPointcut(target);
        // Every assertion references the entities in its join point. Reuse
        // this index for the frequent per-row and per-rendered-axiom lookup.
        var entity = pointcut.getJoinPointAxiom().getSignature().stream().findFirst();
        Stream<OWLAspectAssertionAxiom> candidates = entity.isPresent()
                ? ontology.getReferencingAxioms(entity.get()).stream()
                    .filter(OWLAspectAssertionAxiom.class::isInstance).map(OWLAspectAssertionAxiom.class::cast)
                : ontology.getAxioms(OWLAspectAssertionAxiom.TYPE).stream();
        return candidates.filter(ax -> pointcut.equals(ax.getPointcut()));
    }

    public Set<OWLAspectAssertionAxiom> getAspectAssertionAxioms(OWLOntology ontology, OWLAspect aspect,
                                                                 Imports imports) {
        return ontology.getAxioms(OWLAspectAssertionAxiom.TYPE, imports).stream()
                .filter(ax -> aspect.equals(ax.getAspect())).collect(Collectors.toSet());
    }

    public boolean hasAssertedAspects(OWLOntology ontology, OWLAxiom target) {
        return assertions(ontology, target).findAny().isPresent();
    }

    public boolean hasAspects(OWLOntology ontology) {
        return ontology.getAxiomCount(OWLAspectAssertionAxiom.TYPE) > 0;
    }

    public Stream<OWLClass> getAllAspects(Set<OWLOntology> ontologies) {
        return ontologies.stream().flatMap(o -> o.getClassesInSignature(Imports.INCLUDED).stream())
                .distinct().filter(cls -> isAspectInOntology(cls, ontologies));
    }

    public boolean isAspectInOntology(OWLClassExpression expression, Set<OWLOntology> ontologies) {
        Set<OWLClassExpression> expressions = new HashSet<>();
        expressions.add(expression);
        for (OWLOntology ontology : ontologies) {
            if (expression.isAnonymous()) {
                ontology.getAxioms(AxiomType.EQUIVALENT_CLASSES).stream()
                        .filter(ax -> ax.getClassExpressions().contains(expression))
                        .forEach(ax -> expressions.addAll(ax.getClassExpressions()));
            } else {
                ontology.getEquivalentClassesAxioms(expression.asOWLClass())
                        .forEach(ax -> expressions.addAll(ax.getClassExpressions()));
            }
        }
        return ontologies.stream().flatMap(o -> o.getAxioms(OWLAspectAssertionAxiom.TYPE).stream())
                .anyMatch(ax -> expressions.contains(ax.getAspect().asClassExpression()));
    }

    public Set<OWLAspect> getInferredAspects(OWLOntology ontology, OWLAxiom target) {
        return Collections.emptySet();
    }

    /** The functional parser calls this after applying its AddAxiom. */
    public void addAspect(OWLOntology ontology, OWLAspectAssertionAxiom assertion) {
        if (!ontology.containsAxiom(assertion)) {
            ontology.getOWLOntologyManager().addAxiom(ontology, assertion);
        }
    }

    public void removeAspectAssertionAxiom(OWLOntology ontology, OWLAspectAssertionAxiom assertion) {
        ontology.getOWLOntologyManager().applyChanges(deleteChanges(ontology, assertion));
    }

    /** Build a single undoable edit, retargeting every nested assertion. */
    public List<OWLOntologyChange> editChanges(OWLOntology ontology, OWLAspectAssertionAxiom original,
                                               OWLClassExpression expression) {
        var replacement = factory.getAspectAssertionAxiom(original.getPointcut(),
                getAspect(expression, original.getAnnotations()));
        if (original.equals(replacement)) {
            return List.of();
        }
        return replaceChanges(ontology, original, replacement);
    }

    public List<OWLOntologyChange> deleteChanges(OWLOntology ontology, OWLAspectAssertionAxiom original) {
        return replaceChanges(ontology, original, null);
    }

    /** Replace or delete a target and its assertions in a single change set. */
    public List<OWLOntologyChange> replaceChanges(OWLOntology ontology, OWLAxiom original, OWLAxiom replacement) {
        List<OWLOntologyChange> changes = new ArrayList<>();
        if (original.equals(replacement) || !ontology.containsAxiom(original)) {
            return changes;
        }
        changes.add(new RemoveAxiom(ontology, original));
        if (replacement != null && !ontology.containsAxiom(replacement)) {
            changes.add(new AddAxiom(ontology, replacement));
        }
        // Join points ignore annotations. Only move the descendants if the last
        // annotated variant goes away, otherwise copy them to the new target.
        if (replacement == null || !original.equalsIgnoreAnnotations(replacement)) {
            boolean remove = ontology.getAxiomsIgnoreAnnotations(original).size() == 1;
            if (remove || replacement != null) {
                retarget(ontology, original, replacement, remove, changes);
            }
        }
        return changes;
    }

    private void retarget(OWLOntology ontology, OWLAxiom original, OWLAxiom replacement,
                          boolean remove, List<OWLOntologyChange> changes) {
        for (var child : getAspectAssertionAxioms(ontology, original)) {
            if (remove) {
                changes.add(new RemoveAxiom(ontology, child));
            }
            OWLAspectAssertionAxiom next = null;
            if (replacement != null) {
                next = factory.getAspectAssertionAxiom(new AspectOWLJoinPointAxiomPointcut(replacement), child.getAspect());
                if (!ontology.containsAxiom(next)) {
                    changes.add(new AddAxiom(ontology, next));
                }
            }
            retarget(ontology, child, next, remove, changes);
        }
    }
}

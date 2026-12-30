package xyz.aspectowl.fol.inference;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.tweetyproject.logics.fol.syntax.FolBeliefSet;
import org.tweetyproject.logics.fol.syntax.FolFormula;
import xyz.aspectowl.fol.container.TestData;
import xyz.aspectowl.fol.container.TestDataItem;
import xyz.aspectowl.tptp.tweety.BetterEFOLReasoner;
import xyz.aspectowl.tptp.tweety.BetterTPTPParser;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * @author Ralph Schäfermeier
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
@ParameterizedClass
@MethodSource("beliefBases")
public class FolInferenceTests {
  
  private BetterEFOLReasoner reasoner;
  private final ObjectMapper objectMapper = new ObjectMapper(new YAMLFactory());
  
  @Parameter(0)
  FolBeliefSet beliefBase;
  
  @Parameter(1)
  List<TestDataItem> conjectures;
  
  @BeforeAll
  void init() {
    String eproverHome = System.getenv("EPROVER_HOME");
    if (eproverHome == null)
      throw new RuntimeException("Environment variable EPROVER_HOME must be set to the path of the eProver executable");
    reasoner = new BetterEFOLReasoner(eproverHome);
  }
  
  Stream<Arguments> beliefBases() throws IOException {
    PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
    Resource[] resources = resolver.getResources("classpath*:/fol/*.yaml");
    return Arrays.stream(resources).map(Resource::getFilename).map(this::beliefBaseAndConjectures);
  }
  
  Arguments beliefBaseAndConjectures(String filename) {
    try {
      String filePath = "/fol/" + filename;
      TestData t =
              objectMapper.readValue(
                      FolInferenceTests.class.getResourceAsStream(filePath), TestData.class);
      StringBuilder buf = new StringBuilder();
      int counter = 0;
      for (var item : t.formulae()) {
        buf.append("fof(axiom").append(counter++).append(",axiom,( ").append(item.formula()).append(" )).\n");
      }
      
      return Arguments.of(new BetterTPTPParser().parseBeliefBase(new StringReader(buf.toString())), t.conjectures());
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }
  
  @ParameterizedTest
  @MethodSource("conjectures")
  void formula(FolFormula formula, String label) {
    Assertions.assertTrue(reasoner.query(beliefBase, formula), label);
  }
  
  Stream<Arguments> conjectures() {
    return conjectures.stream().map(item -> Arguments.of(parseConjecture(item.formula()), item.label()));
  }
  
  private FolFormula parseConjecture(String formula) {
    try {
      return new BetterTPTPParser().parseBeliefBase("fof(dummyname,axiom,( " + formula + " )).").stream()
              .findAny()
              .get();
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }
  
}

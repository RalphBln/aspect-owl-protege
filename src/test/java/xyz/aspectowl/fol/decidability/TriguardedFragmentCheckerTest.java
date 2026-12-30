package xyz.aspectowl.fol.decidability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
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
import org.tweetyproject.logics.fol.syntax.FolFormula;
import xyz.aspectowl.fol.container.TestData;
import xyz.aspectowl.tptp.decidability.TriguardedFragmentChecker;
import xyz.aspectowl.tptp.tweety.BetterTPTPParser;

import java.io.IOException;
import java.io.InputStream;
import java.util.stream.Stream;

/**
 * @author Ralph Schäfermeier
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
@DisplayName("FOL Formulae are or are not in the tri-guarded fragment")
@ParameterizedClass(name = "{0}")
@MethodSource("yamlFiles")
public class TriguardedFragmentCheckerTest {

  private final TriguardedFragmentChecker tgfChecker = new TriguardedFragmentChecker();
  private final ObjectMapper objectMapper = new ObjectMapper(new YAMLFactory());
  
  @Parameter(0)
  String filename;
  
  @Parameter(1)
  InputStream in;
  
  private static Stream<Arguments> yamlFiles() throws IOException {
    PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
    Stream<Resource> resources = Stream.concat(
            Stream.of(resolver.getResources("classpath*:/fol/*.yaml")),
            Stream.of(resolver.getResources("classpath*:/fol/triguarded-syntax/*.yaml"))
    );
    return resources.map(TriguardedFragmentCheckerTest::resourceArgument);
  }
  
  private static Arguments resourceArgument(Resource resource) {
    try {
      return Arguments.of(resource.getFilename(), resource.getInputStream());
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }
  
  @ParameterizedTest(name = "Should {2,choice,0#not |1#}be in TGF: {1}: {0}")
  @MethodSource("formulasAndLabels")
  void formula(FolFormula formula, String label, int expectedToBeInFragment) {
    Assertions.assertEquals(expectedToBeInFragment == 1, tgfChecker.isInFragment(formula), label);
  }

  private Stream<Arguments> formulasAndLabels() throws IOException {
    TestData t =
        objectMapper.readValue(in, TestData.class);
    return t.formulae().stream().map(item -> Arguments.of(parseFormula(item.formula()), item.label(), t.inFragment() ^ item.tgfException() ? 1 : 0, item.tgfException() ? 1 : 0));
  }

  private FolFormula parseFormula(String formula) {
    try {
      return new BetterTPTPParser().parseBeliefBase("fof(dummyname,axiom,( " + formula + " )).").stream()
          .findAny()
          .get();
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }
}

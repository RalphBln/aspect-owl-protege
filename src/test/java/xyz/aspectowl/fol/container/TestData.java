package xyz.aspectowl.fol.container;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * @author Ralph Schäfermeier
 */
public record TestData(
        @JsonProperty("title") String title,
        @JsonProperty("comment") String comment,
        @JsonProperty("inFragment") boolean inFragment,
        @JsonProperty("formulae") List<TestDataItem> formulae,
        @JsonProperty("conjectures") List<TestDataItem> conjectures) {
  
  @JsonCreator
  public TestData{}
  
  @Override
  public String toString() {
    return title;
  }
}


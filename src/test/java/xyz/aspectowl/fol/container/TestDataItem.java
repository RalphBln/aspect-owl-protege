package xyz.aspectowl.fol.container;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * @author Ralph Schäfermeier
 */
public record TestDataItem(@JsonProperty("label") String label,
                           @JsonProperty("formula") String formula,
                           @JsonProperty(value = "tgf-exception", defaultValue = "false") boolean tgfException) {
  
  @JsonCreator
  public TestDataItem {}
  
  @Override
  public String toString() {
    return label + ": " + formula;
  }
}

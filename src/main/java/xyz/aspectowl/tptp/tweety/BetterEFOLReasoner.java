package xyz.aspectowl.tptp.tweety;

import org.tweetyproject.commons.util.Shell;
import org.tweetyproject.logics.fol.reasoner.FolReasoner;
import org.tweetyproject.logics.fol.syntax.FolBeliefSet;
import org.tweetyproject.logics.fol.syntax.FolFormula;
import org.tweetyproject.logics.fol.writer.FolWriter;
import xyz.aspectowl.tptp.reasoner.util.UnsortedTPTPWriter;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.regex.Pattern;

/**
 * @author Ralph Schäfermeier
 */
public class BetterEFOLReasoner extends FolReasoner {
  
  /**
   *  String representation of the EProver binary path.
   *  Temporary files are stored in this directory.
   */
  private String binaryLocation;
  
  /**
   * Additional arguments for the call to the EProver binary
   * (Default value is "--auto-schedule" which seems to be working
   * best in general)
   * */
  private String additionalArguments = "--auto-schedule";
  
  /**
   * Shell to run EProver
   */
  private Shell bash;
  
  /**
   * Constructs a new instance pointing to a specific EProver.
   * @param binaryLocation location of the EProver executable on the hard drive
   * @param bash 		     shell to run commands
   */
  public BetterEFOLReasoner(String binaryLocation, Shell bash) {
    this.binaryLocation = binaryLocation;
    this.bash = bash;
    if(!isInstalled())
      System.err.println("The solver does not exist at the specified place");
  }
  
  /**
   * Constructs a new instance pointing to a specific EProver.
   * @param binaryLocation location of the Eprover executable on the hard drive
   */
  public BetterEFOLReasoner(String binaryLocation) {
    this(binaryLocation,Shell.getNativeShell());
  }
  
  /**
   * Sets the additional arguments given to the call of the
   * EProver binary (Default value is "--auto-schedule").
   * @param s some string
   */
  public void setAdditionalArguments(String s){
    this.additionalArguments = s;
  }
  
  /**
   * Returns the additional arguments given to the call of the
   * EProver binary (Default value is "--auto-schedule").
   * @return the additional arguments
   */
  public String getAdditionalArguments(){
    return this.additionalArguments;
  }
  
  /* (non-Javadoc)
   * @see org.tweetyproject.logics.fol.reasoner.FolReasoner#query(org.tweetyproject.logics.fol.syntax.FolBeliefSet, org.tweetyproject.logics.fol.syntax.FolFormula)
   */
  @Override
  public Boolean query(FolBeliefSet kb, FolFormula query) {
    try{
      File file  = File.createTempFile("tmp", ".txt");
      file.deleteOnExit();
      FolWriter printer = new UnsortedTPTPWriter(new PrintWriter(file));
      printer.printBase(kb);
      printer.printQuery((FolFormula) query);
      printer.close();
      
      String cmd = binaryLocation +" " + this.additionalArguments + " --tptp3-format " + file.getAbsolutePath().replaceAll("\\\\", "/");
      String output = bash.run(cmd);
      
      if(Pattern.compile("% Proof found!").matcher(output).find())
        return true;
      if(Pattern.compile("% No proof found!").matcher(output).find())
        return false;
      throw new RuntimeException("Failed to invoke eprover: Eprover returned no result which can be interpreted.");
    }catch(Exception e){
      return false;
    }
  }
  
  /*
   * (non-Javadoc)
   * @see org.tweetyproject.logics.fol.prover.FolTheoremProver#equivalent(org.tweetyproject.logics.fol.FolBeliefSet, org.tweetyproject.logics.fol.syntax.FolFormula, org.tweetyproject.logics.fol.syntax.FolFormula)
   */
  @Override
  public boolean equivalent(FolBeliefSet kb, FolFormula a, FolFormula b) {
    try{
      File file  = File.createTempFile("tmp", ".txt");
      UnsortedTPTPWriter printer = new UnsortedTPTPWriter(new PrintWriter(file));
      printer.printBase(kb);
      printer.printEquivalence(a,b);
      printer.close();
      
      String cmd = binaryLocation + " --tptp3-format " + file.getAbsolutePath().replaceAll("\\\\", "/");
      String output = bash.run(cmd);
      
      if(Pattern.compile("# Proof found!").matcher(output).find())
        return true;
      if(Pattern.compile("# No proof found!").matcher(output).find())
        return false;
      throw new RuntimeException("Failed to invoke eprover: Eprover returned no result which can be interpreted.");
    }catch(Exception e){
      e.printStackTrace();
      return false;
    }
  }
  
  /**
   * Return the path of the EProver binary
   * @return the path of the EProver binary
   */
  public String getBinaryLocation() {
    return binaryLocation;
  }
  
  /**
   * Changes the path of the EProver binary.
   * @param binaryLocation the new path of the EProver binary
   */
  public void setBinaryLocation(String binaryLocation) {
    this.binaryLocation = binaryLocation;
  }
  
  @Override
  public boolean isInstalled() {
    try {
      bash.run(binaryLocation + " --version");
      return true;
    } catch (InterruptedException | IOException e) {
      return false;
    }
    
  }
}


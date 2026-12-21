package sw;

/** Score of aligning one letter with another. */
public interface Substitution {

    int score(char a, char b);

    /** Short name used on the command line and in the API. */
    String name();
}

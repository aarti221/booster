package peakride.android.shell;

/**
 * Shell execution inside Shizuku's user service process.
 * Runs with shell (UID 2000) or root identity, never with the app's identity.
 */
interface IPeakShell {
    /** Executes one typed, allowlisted diagnostic. Returns "exitCode\u0000stdout\u0000stderr". */
    String diagnostic(String operation, String argument);

    /**
     * Developer terminal: runs a free-form command with `sh -c`. Only reachable from the in-app
     * terminal screen, which the user must arm explicitly. Same return encoding as diagnostic().
     */
    String execute(String command);

    /** Identity of the service process, e.g. "uid=2000 sdk=36". Used to prove the service is alive. */
    String info();
}

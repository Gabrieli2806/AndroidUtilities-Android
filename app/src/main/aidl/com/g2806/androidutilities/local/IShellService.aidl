package com.g2806.androidutilities.local;

/** Runs commands as the shell user of this phone. Started by Shizuku; only this app holds its binder. */
interface IShellService {
    /** Shizuku calls this one to end the service. */
    void destroy() = 16777114;

    /** Starts a command whose output (errors too) goes to the pipe, and returns a number for it. */
    int start(String command, in ParcelFileDescriptor output) = 1;

    /** Waits for it and returns its exit code. */
    int waitFor(int id) = 2;

    /** Ends it. */
    void kill(int id) = 3;
}

package converter;

import converter.cli.CliRunner;

/** Точка входа: вся работа выполняется в {@link CliRunner}. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        int exitCode = CliRunner.run();
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }
}

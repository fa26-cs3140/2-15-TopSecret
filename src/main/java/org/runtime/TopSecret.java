package org.runtime;

import org.controller.ProgramControl;
import org.managers.FileHandler;

import java.util.Arrays;

public class TopSecret {
    public static void main(String[] args) {
        if (Arrays.asList(args).contains("-h")) {
            String help = new FileHandler().readFile("help.txt");
            System.out.println(help == null
                    ? "Usage: java -jar TopSecret.jar [-h | -web | -web-admin | --change-password]"
                    : help);
            return;
        }
        try {
            new ProgramControl().run(args);
        } catch (Exception unavailable) {
            System.err.println("Unable to start Top Secret: " + unavailable.getMessage());
        }
    }
}

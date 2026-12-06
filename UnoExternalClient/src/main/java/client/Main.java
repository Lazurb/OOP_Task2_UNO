package client;

import uno.view.UnoGuiView;

public class Main {
    public static void main(String[] args) {
        long seed = (args.length > 0) ? Long.parseLong(args[0]) : 206;
        UnoGuiView.launch(seed);
    }
}
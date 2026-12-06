package uno.view;

import uno.exception.InvalidMoveException;
import uno.extension.GameStorage;
import uno.model.*;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Графическое представление (Swing GUI) в составе библиотеки uno.view.
 * Запускается извне через публичный метод launch() или конструктор.
 */
public class UnoGuiView extends JFrame {

    private static final int BOT_DELAY_MS = 400;

    private final JComboBox<String> modeCombo = new JComboBox<>(new String[]{
            "Человек (Игрок 0) против ботов",
            "Боты против друг друга"
    });
    private final JSpinner playersSpinner = new JSpinner(new SpinnerNumberModel(3, 2, 6, 1));
    private final JTextField seedField = new JTextField("2026", 10);
    private final JButton startButton = new JButton("Новая игра");

    private final JLabel topCardLabel = new JLabel("Верхняя карта: —", SwingConstants.CENTER);
    private final JLabel activeColorLabel = new JLabel("Активный цвет: —", SwingConstants.CENTER);
    private final JLabel turnInfoLabel = new JLabel("Ход: — | Направление: —", SwingConstants.CENTER);
    private final JLabel penaltyLabel = new JLabel("Штраф: 0", SwingConstants.CENTER);
    private final JLabel botsCardsLabel = new JLabel("Карты соперников: —", SwingConstants.CENTER);

    private final JPanel playerCardsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
    private final JCheckBox sayUnoCheckBox = new JCheckBox("Крикнуть «УНО!» при ходе");
    private final JButton drawButton = new JButton("Взять карту / Принять штраф");
    private final JButton challengeButton = new JButton("Оспорить +4!");

    private final JTextArea logArea = new JTextArea(12, 50);

    private GameContext game;
    private Timer botTimer;
    private boolean humanMode;
    private long currentSeed;
    private boolean statsSavedForCurrentGame;

    public UnoGuiView() {
        this(2026L);
    }

    public UnoGuiView(long defaultSeed) {
        super("UNO — Графический интерфейс библиотеки");
        this.seedField.setText(String.valueOf(defaultSeed));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(980, 680);
        setLocationRelativeTo(null);

        initLayout();
        bindEvents();
        setControlsEnabled(false);
    }

    /**
     * Публичная точка входа для запуска GUI из внешнего клиентского приложения.
     */
    public static void launch(long defaultSeed) {
        SwingUtilities.invokeLater(() -> {
            UnoGuiView view = new UnoGuiView(defaultSeed);
            view.setVisible(true);
        });
    }

    public static void launch() {
        launch(2026L);
    }

    private void initLayout() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));
        setContentPane(root);

        JPanel topControlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        topControlPanel.setBorder(new TitledBorder("Параметры партии"));
        topControlPanel.add(new JLabel("Режим:"));
        topControlPanel.add(modeCombo);
        topControlPanel.add(new JLabel("Игроков:"));
        topControlPanel.add(playersSpinner);
        topControlPanel.add(new JLabel("Зерно (Seed):"));
        topControlPanel.add(seedField);
        topControlPanel.add(startButton);
        root.add(topControlPanel, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel(new BorderLayout(10, 10));

        JPanel tablePanel = new JPanel(new GridLayout(3, 2, 10, 8));
        tablePanel.setBorder(new TitledBorder("Состояние игрового стола"));

        topCardLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        activeColorLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        activeColorLabel.setOpaque(true);
        turnInfoLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        penaltyLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        penaltyLabel.setForeground(new Color(180, 30, 30));

        tablePanel.add(topCardLabel);
        tablePanel.add(activeColorLabel);
        tablePanel.add(turnInfoLabel);
        tablePanel.add(penaltyLabel);
        tablePanel.add(botsCardsLabel);
        tablePanel.add(new JLabel("Статистика сохраняется в ./Statistic/*.json", SwingConstants.CENTER));

        centerPanel.add(tablePanel, BorderLayout.NORTH);

        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(new TitledBorder("Ход партии (журнал событий)"));
        centerPanel.add(logScroll, BorderLayout.CENTER);

        root.add(centerPanel, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
        bottomPanel.setBorder(new TitledBorder("Ваша рука (Игрок 0) и действия"));

        JScrollPane cardsScroll = new JScrollPane(playerCardsPanel);
        cardsScroll.setPreferredSize(new Dimension(920, 115));
        bottomPanel.add(cardsScroll, BorderLayout.CENTER);

        JPanel actionButtonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 5));
        sayUnoCheckBox.setFont(new Font("SansSerif", Font.BOLD, 13));
        challengeButton.setBackground(new Color(255, 220, 180));

        actionButtonsPanel.add(sayUnoCheckBox);
        actionButtonsPanel.add(challengeButton);
        actionButtonsPanel.add(drawButton);
        bottomPanel.add(actionButtonsPanel, BorderLayout.SOUTH);

        root.add(bottomPanel, BorderLayout.SOUTH);
    }

    private void bindEvents() {
        startButton.addActionListener(e -> startNewGame());

        drawButton.addActionListener(e -> {
            if (game == null || game.isGameOver()) return;
            try {
                game.drawCardOrAcceptPenalty(0);
                flushGameEvents();
                updateUiState();
                scheduleBotsIfNeeded();
            } catch (InvalidMoveException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Недопустимый ход", JOptionPane.WARNING_MESSAGE);
            }
        });

        challengeButton.addActionListener(e -> {
            if (game == null || game.isGameOver()) return;
            try {
                game.challengeWildDrawFour(0);
                flushGameEvents();
                updateUiState();
                scheduleBotsIfNeeded();
            } catch (InvalidMoveException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Оспаривание невозможно", JOptionPane.WARNING_MESSAGE);
            }
        });
    }

    private void startNewGame() {
        if (botTimer != null && botTimer.isRunning()) {
            botTimer.stop();
        }

        long seed;
        try {
            seed = Long.parseLong(seedField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this,
                    "Необходимо ввести целое число (long) в поле Seed!",
                    "Ошибка ввода Seed", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int playersCount = (Integer) playersSpinner.getValue();
        this.humanMode = (modeCombo.getSelectedIndex() == 0);
        this.currentSeed = seed;
        this.statsSavedForCurrentGame = false;
        this.logArea.setText("");

        game = new GameContext(playersCount, seed);
        game.startNewGame();

        appendLog("=== НОВАЯ ПАРТИЯ (Игроков: " + playersCount + ", Seed: " + seed +
                ", Режим: " + (humanMode ? "Человек vs Боты" : "Только боты") + ") ===");
        flushGameEvents();
        updateUiState();
        scheduleBotsIfNeeded();
    }

    private void scheduleBotsIfNeeded() {
        if (game == null || game.isGameOver()) return;

        boolean isBotTurn = !humanMode || game.getCurrentPlayerIndex() != 0;
        if (!isBotTurn) return;

        botTimer = new Timer(BOT_DELAY_MS, e -> {
            if (game == null || game.isGameOver()) {
                ((Timer) e.getSource()).stop();
                return;
            }

            if (!humanMode || game.getCurrentPlayerIndex() != 0) {
                game.makeBotTurn();
                flushGameEvents();
                updateUiState();
            }

            if (game.isGameOver() || (humanMode && game.getCurrentPlayerIndex() == 0)) {
                ((Timer) e.getSource()).stop();
            }
        });
        botTimer.setRepeats(true);
        botTimer.start();
    }

    private void onHumanCardClicked(Card card) {
        if (game == null || game.isGameOver() || game.getCurrentPlayerIndex() != 0) return;

        CardColor chosenWildColor = null;
        if (card.getColor() == CardColor.WILD) {
            CardColor[] options = {CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE};
            chosenWildColor = (CardColor) JOptionPane.showInputDialog(
                    this,
                    "Выберите новый активный цвет:",
                    "Дикая карта",
                    JOptionPane.QUESTION_MESSAGE,
                    null,
                    options,
                    CardColor.RED
            );
            if (chosenWildColor == null) return;
        }

        boolean saidUno = sayUnoCheckBox.isSelected();
        try {
            game.playCard(0, card, chosenWildColor, saidUno);
            sayUnoCheckBox.setSelected(false);
            flushGameEvents();
            updateUiState();
            scheduleBotsIfNeeded();
        } catch (InvalidMoveException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Недопустимый ход", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void updateUiState() {
        if (game == null) return;

        Card top = game.getDiscardPile().top();
        topCardLabel.setText("Верхняя карта сброса: " + (top != null ? top : "—"));

        CardColor activeColor = game.getCurrentColor();
        activeColorLabel.setText("Активный цвет: " + activeColor);
        activeColorLabel.setBackground(toAwtColor(activeColor));
        activeColorLabel.setForeground(activeColor == CardColor.YELLOW ? Color.BLACK : Color.WHITE);

        turnInfoLabel.setText("Ходит игрок: " + game.getCurrentPlayerIndex() + " | Направление: " + game.getDirection());

        int penalty = game.getPendingPenaltyDraw();
        penaltyLabel.setText(penalty > 0
                ? "ВНИМАНИЕ! Накопленный штраф: +" + penalty + " карт"
                : "Накопленный штраф: 0");

        StringBuilder sb = new StringBuilder("Карты на руках: ");
        for (int i = 0; i < game.getPlayersCount(); i++) {
            sb.append("Игрок ").append(i).append(" [").append(game.getHands().get(i).size()).append("]  ");
        }
        botsCardsLabel.setText(sb.toString());

        playerCardsPanel.removeAll();
        PlayerHand hand0 = game.getHands().get(0);
        hand0.sortHand();

        boolean humanTurn = humanMode && !game.isGameOver() && game.getCurrentPlayerIndex() == 0;
        for (Card c : hand0.getCards()) {
            JButton cardBtn = createCardButton(c, humanTurn && game.isValidMove(c));
            cardBtn.addActionListener(e -> onHumanCardClicked(c));
            playerCardsPanel.add(cardBtn);
        }
        playerCardsPanel.revalidate();
        playerCardsPanel.repaint();

        setControlsEnabled(humanTurn);
        challengeButton.setEnabled(humanTurn && game.getPendingPenaltyDraw() >= 4);

        if (game.isGameOver() && !statsSavedForCurrentGame) {
            statsSavedForCurrentGame = true;
            saveGameStatisticsToJson();
        }
    }

    private JButton createCardButton(Card card, boolean playable) {
        JButton btn = new JButton("<html><center>" + card.getColor() + "<br><b>" + card.getValue() + "</b></center></html>");
        btn.setPreferredSize(new Dimension(115, 72));
        btn.setBackground(toAwtColor(card.getColor()));
        btn.setForeground(card.getColor() == CardColor.YELLOW ? Color.BLACK : Color.WHITE);
        btn.setFocusPainted(false);

        if (playable) {
            btn.setBorder(BorderFactory.createLineBorder(new Color(0, 200, 80), 3));
        } else {
            btn.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 1));
        }
        return btn;
    }

    private Color toAwtColor(CardColor color) {
        if (color == null) return Color.LIGHT_GRAY;
        return switch (color) {
            case RED -> new Color(210, 50, 50);
            case YELLOW -> new Color(240, 200, 40);
            case GREEN -> new Color(45, 160, 75);
            case BLUE -> new Color(45, 110, 210);
            case WILD -> new Color(45, 45, 45);
        };
    }

    private void setControlsEnabled(boolean enabled) {
        drawButton.setEnabled(enabled);
        sayUnoCheckBox.setEnabled(enabled);
        if (!enabled) {
            challengeButton.setEnabled(false);
        }
    }

    private void flushGameEvents() {
        for (String ev : game.consumeEvents()) {
            appendLog("[СОБЫТИЕ] " + ev);
        }
    }

    private void appendLog(String line) {
        logArea.append(line + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    /**
     * Сохраняет статистику и состояние завершённой партии в папку Statistic/
     * отдельным JSON-файлом для каждой игры.
     */
    private void saveGameStatisticsToJson() {
        try {
            Path statsDir = Path.of("Statistic");
            Files.createDirectories(statsDir);

            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS"));
            Path jsonFile = statsDir.resolve("game_" + timestamp + "_seed" + currentSeed + ".json");

            GameStorage.saveToFile(game, jsonFile);

            appendLog(">>> Статистика партии сохранена в JSON: " + jsonFile.getFileName());
            JOptionPane.showMessageDialog(
                    this,
                    "Партия завершена! Победитель: Игрок " + game.getWinnerIndex() +
                            " (очки: " + game.getStats().getWinnerScore() + ").\n" +
                            "Статистика записана в файл:\n" + jsonFile.toAbsolutePath(),
                    "Игра окончена",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (IOException ex) {
            appendLog("[ОШИБКА] Не удалось сохранить JSON-статистику: " + ex.getMessage());
        }
    }
}
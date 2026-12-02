package uno.view;

import uno.exception.InvalidMoveException;
import uno.extension.GameStats;
import uno.extension.GameStorage;
import uno.model.Card;
import uno.model.CardColor;
import uno.model.GameContext;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class UnoGui extends JFrame {
    private GameContext context;
    private boolean humanMode = true;
    private Timer botTimer;

    // Элементы интерфейса
    private final JComboBox<String> modeBox = new JComboBox<>(new String[]{
            "Игрок против ботов", "Боты против ботов"
    });
    private final JSpinner playersSpinner = new JSpinner(new SpinnerNumberModel(4, 2, 10, 1));
    private final JButton startButton = new JButton("Новая игра");

    private final JLabel topCardLabel = new JLabel("—", SwingConstants.CENTER);
    private final JLabel statusLabel = new JLabel("Нажмите «Новая игра» для старта");
    private final JLabel playersInfoLabel = new JLabel(" ");
    private final JTextArea eventLogArea = new JTextArea();

    private final JPanel handPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
    private final JButton drawButton = new JButton("Взять карту / Принять штраф");
    private final JButton challengeButton = new JButton("Оспорить +4");

    public UnoGui() {
        super("UNO — Графический интерфейс (без консоли)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 620);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        initTopPanel();
        initCenterPanel();
        initBottomPanel();

        // Таймер для плавных ходов ботов без зависания окна
        botTimer = new Timer(450, e -> processBotStep());
        setControlsEnabled(false);
    }

    private void initTopPanel() {
        JPanel topContainer = new JPanel(new BorderLayout(8, 8));
        topContainer.setBorder(new EmptyBorder(10, 10, 0, 10));

        JPanel controlBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        controlBar.add(new JLabel("Режим:"));
        controlBar.add(modeBox);
        controlBar.add(new JLabel("Игроков:"));
        controlBar.add(playersSpinner);
        controlBar.add(startButton);
        startButton.addActionListener(e -> startNewGame());

        JPanel statePanel = new JPanel(new BorderLayout(12, 4));
        statePanel.setBorder(BorderFactory.createTitledBorder("Текущее состояние стола"));

        topCardLabel.setOpaque(true);
        topCardLabel.setPreferredSize(new Dimension(170, 55));
        topCardLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        topCardLabel.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 2));

        JPanel infoTextPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        infoTextPanel.add(statusLabel);
        infoTextPanel.add(playersInfoLabel);

        statePanel.add(topCardLabel, BorderLayout.WEST);
        statePanel.add(infoTextPanel, BorderLayout.CENTER);

        topContainer.add(controlBar, BorderLayout.NORTH);
        topContainer.add(statePanel, BorderLayout.CENTER);
        add(topContainer, BorderLayout.NORTH);
    }

    private void initCenterPanel() {
        eventLogArea.setEditable(false);
        eventLogArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(eventLogArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("События игры (из GameContext.consumeEvents)"));
        add(scrollPane, BorderLayout.CENTER);
    }

    private void initBottomPanel() {
        JPanel bottomContainer = new JPanel(new BorderLayout(6, 6));
        bottomContainer.setBorder(new EmptyBorder(0, 10, 10, 10));

        JScrollPane handScroll = new JScrollPane(handPanel);
        handScroll.setPreferredSize(new Dimension(860, 115));
        handScroll.setBorder(BorderFactory.createTitledBorder("Ваши карты (Игрок 0)"));

        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        actionBar.add(drawButton);
        actionBar.add(challengeButton);

        drawButton.addActionListener(e -> {
            try {
                context.drawCardOrAcceptPenalty(0);
                afterAction();
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        challengeButton.addActionListener(e -> {
            try {
                context.challengeWildDrawFour(0);
                afterAction();
            } catch (Exception ex) {
                showError(ex.getMessage());
            }
        });

        bottomContainer.add(handScroll, BorderLayout.CENTER);
        bottomContainer.add(actionBar, BorderLayout.SOUTH);
        add(bottomContainer, BorderLayout.SOUTH);
    }

    private void startNewGame() {
        botTimer.stop();
        humanMode = (modeBox.getSelectedIndex() == 0);
        int playersCount = (Integer) playersSpinner.getValue();

        eventLogArea.setText("");
        context = new GameContext(playersCount, System.currentTimeMillis());
        context.startNewGame();

        afterAction();
    }

    private void processBotStep() {
        if (context == null || context.isGameOver()) {
            botTimer.stop();
            return;
        }
        if (humanMode && context.getCurrentPlayerIndex() == 0) {
            botTimer.stop();
            refreshUI();
            return;
        }

        try {
            context.makeBotTurn();
            afterAction();
        } catch (Exception ex) {
            botTimer.stop();
            appendLog("[ОШИБКА] " + ex.getMessage());
        }
    }

    private void afterAction() {
        for (String event : context.consumeEvents()) {
            appendLog("[СОБЫТИЕ] " + event);
        }

        refreshUI();

        if (context.isGameOver()) {
            botTimer.stop();
            handleGameOver();
            return;
        }

        boolean isBotTurn = !humanMode || context.getCurrentPlayerIndex() != 0;
        if (isBotTurn) {
            if (!botTimer.isRunning()) {
                botTimer.start();
            }
        } else {
            botTimer.stop();
        }
    }

    private void refreshUI() {
        if (context == null) return;

        Card top = context.getDiscardPile().top();
        topCardLabel.setText(top != null ? top.toString() : "—");
        topCardLabel.setBackground(toAwtColor(context.getCurrentColor()));
        topCardLabel.setForeground(context.getCurrentColor() == CardColor.YELLOW ? Color.BLACK : Color.WHITE);

        String penaltyText = context.getPendingPenaltyDraw() > 0
                ? " | ШТРАФ: +" + context.getPendingPenaltyDraw()
                : "";
        statusLabel.setText("Ходит игрок: " + context.getCurrentPlayerIndex()
                + " | Цвет: " + context.getCurrentColor()
                + " | Направление: " + context.getDirection()
                + penaltyText);

        StringBuilder sb = new StringBuilder("Карт на руках: ");
        for (int i = 0; i < context.getPlayersCount(); i++) {
            sb.append("Игрок ").append(i).append(" [")
                    .append(context.getHands().get(i).size()).append("]   ");
        }
        playersInfoLabel.setText(sb.toString());

        boolean humanTurn = humanMode && !context.isGameOver() && context.getCurrentPlayerIndex() == 0;
        setControlsEnabled(humanTurn);
        rebuildHumanHand(humanTurn);
    }

    private void rebuildHumanHand(boolean humanTurn) {
        handPanel.removeAll();
        if (humanMode && context != null) {
            List<Card> cards = context.getHands().get(0).getCards();
            for (Card card : cards) {
                JButton cardBtn = new JButton(card.toString());
                cardBtn.setOpaque(true);
                cardBtn.setBackground(toAwtColor(card.getColor()));
                cardBtn.setForeground(card.getColor() == CardColor.YELLOW ? Color.BLACK : Color.WHITE);

                boolean canPlay = humanTurn && context.isValidMove(card);
                cardBtn.setEnabled(canPlay);
                if (canPlay) {
                    cardBtn.setBorder(BorderFactory.createLineBorder(Color.BLACK, 2));
                }

                cardBtn.addActionListener(e -> playHumanCard(card));
                handPanel.add(cardBtn);
            }
        }
        handPanel.revalidate();
        handPanel.repaint();
    }

    private void playHumanCard(Card card) {
        try {
            CardColor chosenColor = null;
            if (card.getColor() == CardColor.WILD) {
                CardColor[] colors = {CardColor.RED, CardColor.YELLOW, CardColor.GREEN, CardColor.BLUE};
                chosenColor = (CardColor) JOptionPane.showInputDialog(
                        this,
                        "Выберите новый активный цвет:",
                        "Дикая карта",
                        JOptionPane.QUESTION_MESSAGE,
                        null,
                        colors,
                        colors[0]
                );
                if (chosenColor == null) return; // пользователь нажал Отмена
            }

            boolean saidUno = false;
            if (context.getHands().get(0).size() == 2) {
                int answer = JOptionPane.showConfirmDialog(
                        this,
                        "У вас останется 1 карта! Крикнуть «УНО!»?",
                        "УНО!",
                        JOptionPane.YES_NO_OPTION
                );
                saidUno = (answer == JOptionPane.YES_OPTION);
            }

            context.playCard(0, card, chosenColor, saidUno);
            afterAction();
        } catch (InvalidMoveException ex) {
            showError(ex.getMessage());
        }
    }

    private void handleGameOver() {
        setControlsEnabled(false);
        GameStats stats = context.getStats();

        StringBuilder msg = new StringBuilder();
        msg.append("Победитель: Игрок ").append(stats.getWinnerIndex()).append("\n")
                .append("Очки победителя: ").append(stats.getWinnerScore()).append("\n")
                .append("Всего сыграно карт: ").append(stats.getTotalCardsPlayed()).append("\n");

        try {
            Path savedPath = GameStorage.saveGameStats(stats);
            msg.append("\nСтатистика сохранена:\n").append(savedPath.toAbsolutePath());
            appendLog("[СИСТЕМА] Статистика сохранена: " + savedPath.toAbsolutePath());
        } catch (IOException ex) {
            msg.append("\nОшибка сохранения статистики: ").append(ex.getMessage());
        }

        JOptionPane.showMessageDialog(this, msg.toString(), "Игра окончена", JOptionPane.INFORMATION_MESSAGE);
    }

    private void setControlsEnabled(boolean enabled) {
        drawButton.setEnabled(enabled);
        challengeButton.setEnabled(enabled && context != null && context.getPendingPenaltyDraw() >= 4);
    }

    private void appendLog(String text) {
        eventLogArea.append(text + "\n");
        eventLogArea.setCaretPosition(eventLogArea.getDocument().getLength());
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Недопустимый ход", JOptionPane.WARNING_MESSAGE);
    }

    private Color toAwtColor(CardColor color) {
        if (color == null) return Color.LIGHT_GRAY;
        return switch (color) {
            case RED -> new Color(210, 50, 50);
            case YELLOW -> new Color(240, 200, 40);
            case GREEN -> new Color(45, 155, 75);
            case BLUE -> new Color(45, 110, 210);
            case WILD -> new Color(45, 45, 45);
        };
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new UnoGui().setVisible(true));
    }
}
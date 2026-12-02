package client;

import uno.exception.InvalidMoveException;
import uno.extension.GameStats;
import uno.extension.GameStorage;
import uno.model.Card;
import uno.model.CardColor;
import uno.model.GameContext;
import uno.view.ConsoleView;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("=== Добро пожаловать в UNO ===");
        System.out.println("1 — Играть самому против ботов");
        System.out.println("2 — Боты играют друг с другом");
        int mode = readIntInRange(scanner, "Выберите режим (1 или 2): ", 1, 2);

        int playersCount = readIntInRange(scanner, "Введите количество игроков (от 2 до 10): ", 2, 10);

        GameContext context = new GameContext(playersCount, System.currentTimeMillis());
        ConsoleView view = new ConsoleView();

        context.startNewGame();
        view.renderEvents(context);

        while (!context.isGameOver()) {
            if (mode == 1 && context.getCurrentPlayerIndex() == 0) {
                handleHumanTurn(context, view, scanner);
            } else {
                context.makeBotTurn();
            }
            view.renderEvents(context);
        }

        GameStats stats = context.getStats();
        System.out.println("\n=== ИГРА ОКОНЧЕНА ===");
        System.out.println("Победитель: Игрок " + stats.getWinnerIndex());
        System.out.println("Очки победителя: " + stats.getWinnerScore());
        System.out.println("Всего сыграно карт: " + stats.getTotalCardsPlayed());

        try {
            Path savedPath = GameStorage.saveGameStats(stats);
            System.out.println("Статистика игры сохранена в: " + savedPath.toAbsolutePath());
        } catch (IOException e) {
            System.err.println("Не удалось сохранить статистику: " + e.getMessage());
        }
    }

    private static void handleHumanTurn(GameContext context, ConsoleView view, Scanner scanner) {
        while (!context.isGameOver() && context.getCurrentPlayerIndex() == 0) {
            System.out.println("\n--- ВАШ ХОД (Игрок 0) ---");
            view.renderState(context);

            List<Card> cards = context.getHands().get(0).getCards();
            System.out.println("Ваши карты:");
            for (int i = 0; i < cards.size(); i++) {
                Card card = cards.get(i);
                String mark = context.isValidMove(card) ? " [можно сыграть]" : "";
                System.out.println("  " + i + ": " + card + mark);
            }

            System.out.println("Действия:");
            System.out.println("  Введите номер карты (0.." + (cards.size() - 1) + "), чтобы сходить");
            System.out.println("  -1 — Взять карту / Принять штраф");
            if (context.getPendingPenaltyDraw() >= 4) {
                System.out.println("  -2 — Оспорить Wild Draw Four (+4)");
            }

            int choice = readInt(scanner, "Ваш выбор: ");

            try {
                if (choice == -1) {
                    context.drawCardOrAcceptPenalty(0);
                    return;
                } else if (choice == -2) {
                    context.challengeWildDrawFour(0);
                    return;
                } else if (choice >= 0 && choice < cards.size()) {
                    Card chosenCard = cards.get(choice);
                    CardColor chosenColor = null;

                    if (chosenCard.getColor() == CardColor.WILD) {
                        chosenColor = askWildColor(scanner);
                    }

                    boolean saidUno = false;
                    if (cards.size() == 2) {
                        System.out.print("У вас останется 1 карта! Крикнуть «УНО!»? (1 — Да, 0 — Нет): ");
                        saidUno = readIntInRange(scanner, "", 0, 1) == 1;
                    }

                    context.playCard(0, chosenCard, chosenColor, saidUno);
                    return;
                } else {
                    System.out.println("Неверный номер. Попробуйте снова.");
                }
            } catch (InvalidMoveException e) {
                System.out.println("[ОШИБКА ХОДА] " + e.getMessage());
            }
        }
    }

    private static CardColor askWildColor(Scanner scanner) {
        System.out.println("Выберите цвет: 1 — RED, 2 — YELLOW, 3 — GREEN, 4 — BLUE");
        int c = readIntInRange(scanner, "Номер цвета: ", 1, 4);
        return switch (c) {
            case 1 -> CardColor.RED;
            case 2 -> CardColor.YELLOW;
            case 3 -> CardColor.GREEN;
            default -> CardColor.BLUE;
        };
    }

    private static int readInt(Scanner scanner, String prompt) {
        while (true) {
            if (!prompt.isEmpty()) System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Пожалуйста, введите целое число.");
            }
        }
    }

    private static int readIntInRange(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            int val = readInt(scanner, prompt);
            if (val >= min && val <= max) {
                return val;
            }
            System.out.println("Введите число от " + min + " до " + max + ".");
        }
    }
}
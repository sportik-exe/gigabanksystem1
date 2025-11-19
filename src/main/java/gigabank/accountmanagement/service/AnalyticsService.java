package gigabank.accountmanagement.service;

import gigabank.accountmanagement.entity.BankAccount;
import gigabank.accountmanagement.entity.Transaction;
import gigabank.accountmanagement.entity.TransactionType;
import gigabank.accountmanagement.entity.User;
import gigabank.accountmanagement.service.ValidationService;
import gigabank.accountmanagement.service.DateUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;

/**
 * Сервис предоставляет аналитику по операциям пользователей
 */
public class AnalyticsService {
    /**
     * Вывод суммы потраченных средств на категорию за последний месяц
     *
     * @param bankAccount - счет
     * @param category - категория
     */

    private final ValidationService valSer = new ValidationService();
    private final TransactionService tranSer = new TransactionService();

    public BigDecimal getMonthlySpendingByCategory(BankAccount bankAccount, String category) {

        if (!valSer.isValidBankAccount(bankAccount) || !valSer.isValidCategory(category))
            return BigDecimal.ZERO;

        YearMonth prevMonth = YearMonth.now().minusMonths(1);
        LocalDateTime start = DateUtils.getMonthStart(prevMonth);
        LocalDateTime end = DateUtils.getMonthEnd();

        BigDecimal amount = bankAccount.getTransactions().stream()
                .filter(t -> TransactionType.PAYMENT.equals(t.getType()))
                .filter(t -> t.getCategory().equals(category))
                .filter(t -> !t.getCreatedDate().isBefore(start) && t.getCreatedDate().isBefore(end))
                .map(Transaction::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return amount;
    }

    /**
     * Вывод суммы потраченных средств на n категорий за последний месяц
     * со всех счетов пользователя
     *
     * @param user       - пользователь
     * @param categories - категории
     * @return мапа категория - сумма потраченных средств
     */
    public Map<String, BigDecimal> getMonthlySpendingByCategories(User user, Set<String> categories) {

        Set<String> validCategories = tranSer.validateCategories(categories);

        if (!valSer.isValidUser(user) || categories == null || validCategories.isEmpty())
            return Collections.emptyMap();

        YearMonth prevMonth = YearMonth.now().minusMonths(1);
        LocalDateTime start = DateUtils.getMonthStart(prevMonth);
        LocalDateTime end = DateUtils.getMonthEnd();

        return user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .filter(t -> TransactionType.PAYMENT.equals(t.getType()))
                .filter(t -> validCategories.contains(t.getCategory()))
                .filter(t -> t.getCreatedDate() != null
                        && !t.getCreatedDate().isBefore(start)
                        && t.getCreatedDate().isBefore(end))
                .collect(Collectors.groupingBy(Transaction::getCategory,
                        Collectors.reducing(BigDecimal.ZERO, Transaction::getValue, BigDecimal::add)));
    }

    /**
     * Вывод платежных операций по всем счетам и по всем категориям от наибольшей к наименьшей
     *
     * @param user - пользователь
     * @return мапа категория - все операции совершенные по ней
     */
    public LinkedHashMap<String, List<Transaction>> getTransactionHistorySortedByAmount(User user) {

        if (!valSer.isValidUser(user))
            return new LinkedHashMap<>();

        LinkedHashMap<String, List<Transaction>> result = new LinkedHashMap<>();

        List<Transaction> transactions = user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .filter(t -> TransactionType.PAYMENT.equals(t.getType()))
                .sorted(Comparator.comparing(Transaction::getValue).reversed())
                .toList();

        for (Transaction transaction : transactions) {
            result.computeIfAbsent(transaction.getCategory(), k -> new ArrayList<>()).add(transaction);
        }

        return result;
    }

    /**
     * Вывод последних N транзакций пользователя
     *
     * @param user - пользователь
     * @param n    - кол-во последних транзакций
     */
    public List<Transaction> getLastNTransaction(User user, int n) {

        if (!valSer.isValidUser(user))
            return List.of();

        List<Transaction> result = user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .sorted(Comparator.comparing(Transaction::getCreatedDate))
                .toList();

        int start = Math.max(0, result.size() - n);

        return result.subList(start, result.size());
    }

    /**
     * Вывод топ-N самых больших платежных  транзакций пользователя
     *
     * @param user - пользователь
     * @param n    - кол-во последних транзакций
     */
    public PriorityQueue<Transaction> getTopNLargestTransactions(User user, int n) {

        if (!valSer.isValidUser(user))
            return new PriorityQueue<>();

        PriorityQueue<Transaction> result =
                new PriorityQueue<>(Comparator.comparing(Transaction::getValue));

        user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .filter(t -> TransactionType.PAYMENT.equals(t.getType()))
                .forEach(t -> {
                    if (result.size() < n) {
                        result.offer(t);
                    } else if (result.peek() != null
                            && result.peek().getValue().compareTo(t.getValue()) < 0) {
                        result.poll();
                        result.offer(t);
                    }
                });

        return result;
    }

    public void analyzePerformance(User user) {

        List<Transaction> allTransactions = user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .collect(Collectors.toList());

        System.out.println("Всего транзакций: " + allTransactions.size());

        long start = System.currentTimeMillis();

        allTransactions.stream()
                .filter(t -> TransactionType.PAYMENT.equals(t.getType()))
                .sorted((t1, t2) -> t2.getValue().compareTo(t1.getValue()))
                .count();
        long end = System.currentTimeMillis();
        System.out.println("Время обычного потока: " + (end - start) + " мс");

        start = System.currentTimeMillis();

        allTransactions.parallelStream()
                .filter(t -> TransactionType.PAYMENT.equals(t.getType()))
                .sorted(Comparator.comparing(Transaction::getValue).reversed())
                .count();

        end = System.currentTimeMillis();
        System.out.println("Время параллельного потока: " + (end - start) + " мс");
    }

    public List<Transaction> filterTransactions(User user, Predicate<Transaction> predicate) {
        if (!valSer.isValidUser(user)) return List.of();

        return user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .filter(predicate)
                .collect(Collectors.toList());
    }

    public List<String> transformTransactions(User user, Function<Transaction, String> mapper) {
        if (!valSer.isValidUser(user)) return List.of();

        return user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .map(mapper)
                .collect(Collectors.toList());
    }

    public void processTransactions(User user, Consumer<Transaction> consumer) {
        if (!valSer.isValidUser(user)) return;

        user.getBankAccounts().stream()
                .flatMap(acc -> acc.getTransactions().stream())
                .forEach(consumer);
    }

    public List<Transaction> createTransactionList(Supplier<List<Transaction>> supplier) {
        return supplier.get();
    }

    public List<Transaction> mergeTransactionLists(
            List<Transaction> list1,
            List<Transaction> list2,
            BiFunction<List<Transaction>, List<Transaction>, List<Transaction>> merger) {

        return merger.apply(list1, list2);
    }
}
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
        BigDecimal amount = BigDecimal.ZERO;
        if (!valSer.isValidBankAccount(bankAccount) || !valSer.isValidCategory(category))
            return amount;
        YearMonth prevMonth = YearMonth.now().minusMonths(1);
        LocalDateTime start = DateUtils.getMonthStart(prevMonth);
        LocalDateTime end = DateUtils.getMonthEnd();

        for (Transaction transaction : bankAccount.getTransactions()) {
            if (TransactionType.PAYMENT.equals(transaction.getType())
                    && transaction.getCategory().equals(category)) {

                LocalDateTime dt = transaction.getCreatedDate();
                if (!dt.isBefore(start) && dt.isBefore(end)) {
                    amount = amount.add(transaction.getValue());
                }

            }
        }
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
        Map<String, BigDecimal> result = new HashMap<>();
        Set<String> validCategories = tranSer.validateCategories(categories);
        if (!valSer.isValidUser(user) || categories == null || validCategories.isEmpty())
            return result;

        YearMonth prevMonth = YearMonth.now().minusMonths(1);
        LocalDateTime start = DateUtils.getMonthStart(prevMonth);
        LocalDateTime end = DateUtils.getMonthEnd();

        for (BankAccount bankAccount : user.getBankAccounts()) {
            for (Transaction transaction : bankAccount.getTransactions()) {
                if (TransactionType.PAYMENT.equals(transaction.getType())
                        && validCategories.contains(transaction.getCategory())) {

                    LocalDateTime dt = transaction.getCreatedDate();
                    if (dt != null && !dt.isBefore(start) && dt.isBefore(end)) {
                        result.merge(transaction.getCategory(), transaction.getValue(), BigDecimal::add);
                    }
                }
            }
        }

        return result;
    }

    /**
     * Вывод платежных операций по всем счетам и по всем категориям от наибольшей к наименьшей
     *
     * @param user - пользователь
     * @return мапа категория - все операции совершенные по ней
     */
    public LinkedHashMap<String, List<Transaction>> getTransactionHistorySortedByAmount(User user) {
        LinkedHashMap<String, List<Transaction>> result = new LinkedHashMap<>();

        if (!valSer.isValidUser(user))
            return result;

        List<Transaction> transactions = new ArrayList<>();
        for (BankAccount bankAccount : user.getBankAccounts()) {
            for (Transaction transaction : bankAccount.getTransactions()) {
                if (TransactionType.PAYMENT.equals(transaction.getType()))
                    transactions.add(transaction);
            }
        }
        transactions.sort(Comparator.comparing(Transaction::getValue).reversed());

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

            List<Transaction> result = new ArrayList<>();

            if (!valSer.isValidUser(user))
                return result;

            List<Transaction> allTransaction = new ArrayList<>();
            for (BankAccount bankAccount : user.getBankAccounts()) {
                allTransaction.addAll(bankAccount.getTransactions());
            }

            allTransaction.sort(Comparator.comparing(Transaction::getCreatedDate));

            int start = Math.max(0, allTransaction.size() - n);

            result.addAll(allTransaction.subList(start, allTransaction.size()));

            return result;
        }

    /**
     * Вывод топ-N самых больших платежных  транзакций пользователя
     *
     * @param user - пользователь
     * @param n    - кол-во последних транзакций
     */
    public PriorityQueue<Transaction> getTopNLargestTransactions(User user, int n) {
        PriorityQueue<Transaction> result = new PriorityQueue<>();

        if (!valSer.isValidUser(user))
            return result;

        for (BankAccount bankAccount : user.getBankAccounts()) {
            for (Transaction transaction : bankAccount.getTransactions()) {
                if (TransactionType.PAYMENT.equals(transaction.getType())) {
                    if (result.size() < n)
                        result.offer(transaction);
                    else if (result.peek() != null
                            && result.peek().getValue().compareTo(transaction.getValue()) < 0) {
                        result.poll();
                        result.offer(transaction);
                    }
                }
            }
        }

        return result;
    }
}
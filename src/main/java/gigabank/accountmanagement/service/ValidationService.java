package gigabank.accountmanagement.service;

import gigabank.accountmanagement.entity.BankAccount;
import gigabank.accountmanagement.entity.User;

public class ValidationService {

    public boolean isValidBankAccount(BankAccount account) {
        return account != null && account.getTransactions() != null;
    }

    public boolean isValidCategory(String category) {
        return category != null && !category.isBlank();
    }

    public boolean isValidUser(User user) {
        return user != null && user.getBankAccounts() != null;
    }
}

package com.example.supermarket;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class CustomerDashboardActivity extends AppCompatActivity {

    private Button btnLogout, btnBuyCoke, btnBuyFanta, btnBuySprite;
    private Spinner spinnerBranches;
    private FirebaseFirestore db;

    // Fixed Price per unit
    private static final int UNIT_PRICE = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_dashboard);

        db = FirebaseFirestore.getInstance();

        // Initialize Views
        btnLogout = findViewById(R.id.btnLogout);
        spinnerBranches = findViewById(R.id.spinnerBranches);
        btnBuyCoke = findViewById(R.id.btnBuyCoke);
        btnBuyFanta = findViewById(R.id.btnBuyFanta);
        btnBuySprite = findViewById(R.id.btnBuySprite);

        // Setup Spinner
        String[] branches = {"Nairobi HQ", "Kisumu", "Mombasa", "Nakuru", "Eldoret"};
        spinnerBranches.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, branches));

        // Setup Buttons
        btnBuyCoke.setOnClickListener(v -> checkStockAndBuy("Coca Cola"));
        btnBuyFanta.setOnClickListener(v -> checkStockAndBuy("Fanta"));
        btnBuySprite.setOnClickListener(v -> checkStockAndBuy("Sprite"));

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(CustomerDashboardActivity.this, MainActivity.class));
            finish();
        });
    }

    // --- STEP 1: CHECK MAX AVAILABLE STOCK ---
    private void checkStockAndBuy(String drinkName) {
        String branch = spinnerBranches.getSelectedItem().toString();
        String inventoryID = branch + "_" + drinkName;

        Toast.makeText(this, "Checking availability...", Toast.LENGTH_SHORT).show();

        db.collection("inventory").document(inventoryID).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists() && doc.getLong("count") != null) {
                        long availableStock = doc.getLong("count");

                        if (availableStock > 0) {
                            // Stock exists, Ask user for Quantity
                            showPurchaseDialog(drinkName, branch, availableStock);
                        } else {
                            Toast.makeText(this, "Sorry! " + drinkName + " is OUT OF STOCK at " + branch, Toast.LENGTH_LONG).show();
                        }
                    } else {
                        Toast.makeText(this, "Item unavailable at this branch.", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Network Error", Toast.LENGTH_SHORT).show());
    }

    // --- STEP 2: SHOW DIALOG FOR QUANTITY & PHONE ---
    private void showPurchaseDialog(String drinkName, String branch, long maxStock) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Buy " + drinkName);
        builder.setMessage("Price: " + UNIT_PRICE + " KES each\nAvailable: " + maxStock);

        // Create a layout to hold two inputs (Quantity and Phone)
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 20, 50, 20);

        // Input 1: Quantity
        final EditText inputQty = new EditText(this);
        inputQty.setHint("Quantity (e.g. 2)");
        inputQty.setInputType(InputType.TYPE_CLASS_NUMBER);
        layout.addView(inputQty);

        // Input 2: Phone Number
        final EditText inputPhone = new EditText(this);
        inputPhone.setHint("M-Pesa Phone (07...)");
        inputPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        layout.addView(inputPhone);

        builder.setView(layout);

        builder.setPositiveButton("PAY NOW", (dialog, which) -> {
            String qtyStr = inputQty.getText().toString().trim();
            String phone = inputPhone.getText().toString().trim();

            // Validation Logic
            if (qtyStr.isEmpty() || phone.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show();
                return;
            }

            int quantity = Integer.parseInt(qtyStr);

            if (quantity <= 0) {
                Toast.makeText(this, "Quantity must be at least 1", Toast.LENGTH_SHORT).show();
            } else if (quantity > maxStock) {
                // Prevent buying more than available
                Toast.makeText(this, "Only " + maxStock + " items available!", Toast.LENGTH_LONG).show();
            } else {
                // Valid! Proceed to pay
                initiatePayment(phone, drinkName, branch, quantity, maxStock);
            }
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    // --- STEP 3: CALCULATE TOTAL PRICE & PAY ---
    private void initiatePayment(String phone, String drink, String branch, int quantity, long currentStock) {
        int totalAmount = quantity * UNIT_PRICE; // e.g. 5 * 100 = 500

        Toast.makeText(this, "Requesting Ksh " + totalAmount + "...", Toast.LENGTH_SHORT).show();


        // stick to 1 KES for the API test to save money

        MpesaHelper.pay(phone, 1, new MpesaHelper.PaymentListener() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    Toast.makeText(CustomerDashboardActivity.this, "Payment Successful!", Toast.LENGTH_LONG).show();
                    recordSale(drink, branch, quantity, totalAmount, currentStock);
                });
            }
            @Override
            public void onError(String error) {
                runOnUiThread(() -> Toast.makeText(CustomerDashboardActivity.this, "Payment Failed: " + error, Toast.LENGTH_LONG).show());
            }
        });
    }

    // --- STEP 4: RECORD SALE & REDUCE STOCK BY QUANTITY ---
    private void recordSale(String drink, String branch, int quantity, int totalPaid, long oldStock) {
        // 1. Save Order Log
        Map<String, Object> order = new HashMap<>();
        order.put("drink", drink);
        order.put("branch", branch);
        order.put("quantity", quantity);   // Save how many they bought
        order.put("price", totalPaid);     // Save total money (e.g. 500)
        order.put("date", new Date());
        order.put("customer", FirebaseAuth.getInstance().getCurrentUser().getEmail());

        db.collection("orders").add(order);

        // 2. Reduce Stock Count (Old Stock - Quantity Bought)
        long newStock = oldStock - quantity;

        db.collection("inventory").document(branch + "_" + drink)
                .update("count", newStock)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(CustomerDashboardActivity.this, "Order Complete! Purchased " + quantity + " items.", Toast.LENGTH_LONG).show();
                });
    }
}
package com.example.supermarket;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public class AdminDashboardActivity extends AppCompatActivity {

    private TextView tvReport, tvStockStatus;
    private Button btnRefresh, btnLogout, btnSubmitRestock;
    private Spinner spinnerBranch, spinnerDrink;
    private EditText etQuantity;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        db = FirebaseFirestore.getInstance();

        // 1. Initialize Views
        tvReport = findViewById(R.id.tvReport);
        tvStockStatus = findViewById(R.id.tvStockStatus);
        btnRefresh = findViewById(R.id.btnRefresh);
        btnLogout = findViewById(R.id.btnLogoutAdmin);
        spinnerBranch = findViewById(R.id.spinnerRestockBranch);
        spinnerDrink = findViewById(R.id.spinnerRestockDrink);
        etQuantity = findViewById(R.id.etRestockQuantity);
        btnSubmitRestock = findViewById(R.id.btnSubmitRestock);

        // 2. Setup Spinners
        String[] branches = {"Nairobi HQ", "Kisumu", "Mombasa", "Nakuru", "Eldoret"};
        String[] drinks = {"Coca Cola", "Fanta", "Sprite"};

        spinnerBranch.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, branches));
        spinnerDrink.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, drinks));

        // 3. Listeners
        btnRefresh.setOnClickListener(v -> refreshAllData());
        btnSubmitRestock.setOnClickListener(v -> performRestock());
        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(AdminDashboardActivity.this, MainActivity.class));
            finish();
        });

        // 4. Load Data Initially
        refreshAllData();
    }

    private void refreshAllData() {
        loadSalesData();
        checkInventoryLevels();
    }

    // --- LOGIC 1: INVENTORY STATUS  ---
    private void checkInventoryLevels() {
        tvStockStatus.setText("Scanning inventory...");

        db.collection("inventory").get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    Map<String, Map<String, Long>> inventoryMap = new TreeMap<>();

                    for (DocumentSnapshot doc : queryDocumentSnapshots) {
                        Long count = doc.getLong("count");
                        if (count == null) count = 0L;

                        String rawID = doc.getId();
                        String[] parts = rawID.split("_");

                        if (parts.length >= 2) {
                            String branch = parts[0];
                            String drink = parts[1];

                            if (!inventoryMap.containsKey(branch)) {
                                inventoryMap.put(branch, new HashMap<>());
                            }
                            inventoryMap.get(branch).put(drink, count);
                        }
                    }

                    StringBuilder sb = new StringBuilder();
                    if (inventoryMap.isEmpty()) sb.append("Inventory is empty.");

                    for (String branch : inventoryMap.keySet()) {
                        sb.append(" ").append(branch.toUpperCase()).append("\n");
                        Map<String, Long> drinks = inventoryMap.get(branch);
                        for (Map.Entry<String, Long> entry : drinks.entrySet()) {
                            String drinkName = entry.getKey();
                            Long count = entry.getValue();

                            if (count == 0) sb.append("   🔴 ").append(drinkName).append(": OUT OF STOCK\n");
                            else if (count < 10) sb.append("   ⚠️ ").append(drinkName).append(": ").append(count).append(" (Low)\n");
                            else sb.append("   ✅ ").append(drinkName).append(": ").append(count).append("\n");
                        }
                        sb.append("\n");
                    }
                    tvStockStatus.setText(sb.toString());
                })
                .addOnFailureListener(e -> tvStockStatus.setText("Error checking stock."));
    }

    // --- LOGIC 2: RESTOCKING ---
    private void performRestock() {
        String branch = spinnerBranch.getSelectedItem().toString();
        String drink = spinnerDrink.getSelectedItem().toString();
        String qtyStr = etQuantity.getText().toString();

        if (qtyStr.isEmpty()) {
            Toast.makeText(this, "Enter Quantity", Toast.LENGTH_SHORT).show();
            return;
        }

        int newStockLevel = Integer.parseInt(qtyStr);
        String inventoryID = branch + "_" + drink;

        Map<String, Object> data = new HashMap<>();
        data.put("count", newStockLevel);

        db.collection("inventory").document(inventoryID).set(data)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Stock Updated!", Toast.LENGTH_SHORT).show();
                    etQuantity.setText("");
                    checkInventoryLevels();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Update Failed", Toast.LENGTH_SHORT).show());
    }

    // --- LOGIC 3: SALES REPORT  ---
    private void loadSalesData() {
        tvReport.setText("Calculating Detailed Report...");
        db.collection("orders").get()
                .addOnSuccessListener(this::generateHierarchicalReport)
                .addOnFailureListener(e -> tvReport.setText("Error: " + e.getMessage()));
    }

    private void generateHierarchicalReport(QuerySnapshot data) {
        Map<String, Map<String, Integer>> reportData = new TreeMap<>();
        double grandTotalRevenue = 0;
        int grandTotalUnits = 0;

        for (DocumentSnapshot doc : data.getDocuments()) {
            String branch = doc.getString("branch");
            String drink = doc.getString("drink");
            Double price = doc.getDouble("price"); // This is total price paid (e.g. 400)

            // --- FETCH QUANTITY ---
            Long qtyLong = doc.getLong("quantity");
            int quantity = (qtyLong != null) ? qtyLong.intValue() : 1;
            // Logic: If 'quantity' exists (New Order), use it. If null (Old Order), assume 1.

            if (branch == null) branch = "Unknown";
            if (drink == null) drink = "Unknown";
            if (price == null) price = 0.0;

            grandTotalRevenue += price;
            grandTotalUnits += quantity; // Add actual quantity, not just 1

            if (!reportData.containsKey(branch)) {
                reportData.put(branch, new HashMap<>());
            }
            Map<String, Integer> branchDrinks = reportData.get(branch);

            // Add quantity to the branch total
            int currentCount = branchDrinks.containsKey(drink) ? branchDrinks.get(drink) : 0;
            branchDrinks.put(drink, currentCount + quantity);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("============================\n");
        sb.append("   SUPERMARKET SALES REPORT \n");
        sb.append("============================\n\n");

        for (String branchName : reportData.keySet()) {
            sb.append(" BRANCH: ").append(branchName.toUpperCase()).append("\n");
            Map<String, Integer> drinks = reportData.get(branchName);
            double branchTotal = 0;

            for (Map.Entry<String, Integer> entry : drinks.entrySet()) {
                String drinkName = entry.getKey();
                int count = entry.getValue();
                double amount = count * 100.0; // Estimate revenue based on unit count
                branchTotal += amount;

                sb.append("   - ").append(drinkName).append(": ").append(count).append(" units")
                        .append(" (Ksh ").append((int)amount).append(")\n");
            }
            sb.append("   ------------------------\n");
            sb.append("    Branch Total: Ksh ").append((int)branchTotal).append("\n\n");
        }

        sb.append("============================\n");
        sb.append(" GRAND TOTAL REVENUE: Ksh ").append((int)grandTotalRevenue).append("\n");
        sb.append(" TOTAL UNITS SOLD:    ").append(grandTotalUnits).append("\n");
        sb.append("============================\n");

        tvReport.setText(sb.toString());
    }
}
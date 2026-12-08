package com.doubleshotdevs.brewloop;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.doubleshotdevs.brewloop.PointsTransaction;
import com.doubleshotdevs.brewloop.R;
import com.doubleshotdevs.brewloop.RewardsHelper;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shows the points balance of the customer, the progress to the next reward
 * and the points history.
 */
public class RewardsActivity extends AppCompatActivity {

    /**
     * Optional extra kept for existing callers. The screen always shows the signed-in
     * user's own points, so a different UID passed here is ignored.
     */
    public static final String EXTRA_USER_ID = "userID";

    private TextView textViewBalance;
    private TextView textViewProgress;
    private ProgressBar progressBar;

    private final ArrayList<String> historyLines = new ArrayList<>();
    private ArrayAdapter<String> historyAdapter;

    private DatabaseReference balanceReference;
    private Query historyQuery;
    private ValueEventListener balanceListener;
    private ValueEventListener historyListener;

    /** Sets up the screen and the Firebase listeners for the signed in customer. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Points are read only for the signed-in customer, never a sample or passed-in ID.
        String userID = Session.requireSignedInUid(this);
        if (userID == null) {
            return;
        }
        setContentView(R.layout.activity_rewards);

        textViewBalance = findViewById(R.id.textViewBalance);
        textViewProgress = findViewById(R.id.textViewProgress);
        progressBar = findViewById(R.id.progressBarRewards);
        ListView listViewHistory = findViewById(R.id.listViewHistory);
        listViewHistory.setEmptyView(findViewById(R.id.textViewEmptyHistory));
        findViewById(R.id.buttonBackRewards).setOnClickListener(v -> finish());

        historyAdapter = new ArrayAdapter<>(this, R.layout.item_points_history, historyLines);
        listViewHistory.setAdapter(historyAdapter);

        FirebaseDatabase database = FirebaseAccess.database();
        balanceReference = FirebaseAccess.userProfile(database, userID)
                .child(User.FIELD_POINTS_BALANCE);
        historyQuery = database.getReference(FirebaseNodes.POINTS_TRANSACTION)
                .orderByChild("userID").equalTo(userID);

        balanceListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Integer balance = snapshot.getValue(Integer.class);
                showBalance(balance == null ? 0 : balance);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(RewardsActivity.this, "Could not load points", Toast.LENGTH_SHORT).show();
            }
        };

        historyListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                historyLines.clear();
                List<PointsTransaction> transactions = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    PointsTransaction transaction = child.getValue(PointsTransaction.class);
                    if (transaction != null) {
                        transactions.add(transaction);
                    }
                }
                Collections.sort(transactions, (first, second) -> compareNewestFirst(first, second));
                for (PointsTransaction transaction : transactions) {
                    historyLines.add(describe(transaction));
                }
                historyAdapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(RewardsActivity.this, "Could not load history", Toast.LENGTH_SHORT).show();
            }
        };
    }


    /** Starts listening for changes to the balance and the history. */
    @Override
    protected void onStart() {
        super.onStart();
        if (balanceReference == null) {
            return;
        }
        balanceReference.addValueEventListener(balanceListener);
        historyQuery.addValueEventListener(historyListener);
    }


    /** Stops listening when the screen is not visible. */
    @Override
    protected void onStop() {
        super.onStop();
        if (balanceReference == null) {
            return;
        }
        balanceReference.removeEventListener(balanceListener);
        historyQuery.removeEventListener(historyListener);
    }

    /** Shows the balance and tells how many points are left for a reward. */
    private void showBalance(int balance) {
        textViewBalance.setText(balance + " points");
        progressBar.setProgress(Math.min(balance, RewardsHelper.POINTS_FOR_FREE_DRINK));

        if (balance >= RewardsHelper.POINTS_FOR_FREE_DRINK) {
            textViewProgress.setText("You have a reward available! Redeem it at checkout");
        } else {
            int remaining = RewardsHelper.POINTS_FOR_FREE_DRINK - balance;
            textViewProgress.setText(remaining + " more points until a reward");
        }
    }

    /**
     * Puts the newest points first. Order ids made by the app are created in time order,
     * so a bigger id is newer. For the same order, the earned points come first.
     */
    private static int compareNewestFirst(PointsTransaction first, PointsTransaction second) {
        String firstOrder = first.orderID == null ? "" : first.orderID;
        String secondOrder = second.orderID == null ? "" : second.orderID;
        boolean firstIsNew = firstOrder.startsWith("-");
        boolean secondIsNew = secondOrder.startsWith("-");
        if (firstIsNew != secondIsNew) {
            return firstIsNew ? -1 : 1;
        }
        int byOrder = secondOrder.compareTo(firstOrder);
        if (byOrder != 0) {
            return byOrder;
        }
        boolean firstEarn = "earn".equals(first.type);
        boolean secondEarn = "earn".equals(second.type);
        if (firstEarn == secondEarn) {
            return 0;
        }
        return firstEarn ? -1 : 1;
    }

    /** Makes one line of text for the points history. */
    private String describe(PointsTransaction transaction) {
        String action = "earn".equals(transaction.type) ? "Earned " : "Redeemed ";
        return action + Math.abs(transaction.points) + " points (order " + transaction.orderID + ")";
    }
}

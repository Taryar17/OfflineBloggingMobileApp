package uk.wlv.offlinebloggingapp;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import uk.wlv.offlinebloggingapp.database.DatabaseHelper;

public class SearchActivity extends AppCompatActivity {

    private static final String TAG = "SearchActivity";

    private EditText editTextSearch;
    private Button btnSearch;
    private RecyclerView recyclerViewSearchResults;
    private LinearLayout emptySearchView;
    private TextView textViewEmptySearch;
    private MessageAdapter searchAdapter;
    private DatabaseHelper databaseHelper;
    private Toolbar toolbar;
    private LinearLayout searchInputContainer;
    private String currentSearchQuery = "";
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        Log.d(TAG, "SearchActivity created");

        // Initialize database helper
        databaseHelper = new DatabaseHelper(this);
        initializeViews();
        setupToolbar();
        setupRecyclerView();
        setupSearchListeners();
        editTextSearch.requestFocus();


        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.showSoftInput(editTextSearch, InputMethodManager.SHOW_IMPLICIT);
    }

    private void initializeViews() {
        try {
            toolbar = findViewById(R.id.toolbar);
            editTextSearch = findViewById(R.id.editTextSearch);
            btnSearch = findViewById(R.id.btnSearch);
            recyclerViewSearchResults = findViewById(R.id.recyclerViewSearchResults);
            emptySearchView = findViewById(R.id.emptySearchView);
            textViewEmptySearch = findViewById(R.id.textViewEmptySearch);

            searchInputContainer = findViewById(R.id.searchInputContainer);

            Log.d(TAG, "Views initialized");
            LinearLayout selectionActionBar = findViewById(R.id.selectionActionBar);
            if (selectionActionBar != null) {
                selectionActionBar.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error initializing views", e);
            Toast.makeText(this, "Error initializing search", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupToolbar() {
        if (toolbar == null) {
            Log.e(TAG, "Toolbar is null!");
            return;
        }

        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }

        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }



    private void setupRecyclerView() {
        searchAdapter = new MessageAdapter(this);
        recyclerViewSearchResults.setLayoutManager(new LinearLayoutManager(this));
        recyclerViewSearchResults.setAdapter(searchAdapter);

        // Set item click listener for search results
        searchAdapter.setOnItemClickListener(new MessageAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(int position) {
                // Normal mode only, open for editing
                Message message = searchAdapter.getItemAt(position);
                if (message != null) {
                    // Open message in edit mode
                    Intent intent = new Intent(SearchActivity.this, CreateEditMessageActivity.class);
                    intent.putExtra("MESSAGE_ID", (long) message.getId());
                    startActivity(intent);
                }
            }

            @Override
            public void onItemLongClick(int position) {

                Toast.makeText(SearchActivity.this,
                        "Selection disabled in search results",
                        Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onSelectionChanged(int selectedCount) {

            }

        });
    }

    private void setupSearchListeners() {
        // Search button click listener
        btnSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                performSearch();
            }
        });

        // Search on key press
        editTextSearch.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                        actionId == EditorInfo.IME_ACTION_GO ||
                        (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER &&
                                event.getAction() == KeyEvent.ACTION_DOWN)) {
                    performSearch();
                    return true;
                }
                return false;
            }
        });


        editTextSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {

            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void performSearch() {
        currentSearchQuery = editTextSearch.getText().toString().trim();

        if (currentSearchQuery.isEmpty()) {
            Toast.makeText(this, "Please enter search text", Toast.LENGTH_SHORT).show();
            return;
        }

        Log.d(TAG, "Searching for: " + currentSearchQuery);


        List<Message> searchResults = databaseHelper.searchMessages(currentSearchQuery);


        updateSearchResults(searchResults, currentSearchQuery);


        View currentFocus = getCurrentFocus();
        if (currentFocus != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(currentFocus.getWindowToken(), 0);
        }
    }

    private void updateSearchResults(List<Message> results, String searchText) {
        Log.d(TAG, "Search results count: " + results.size());

        if (searchAdapter != null) {
            searchAdapter.setMessages(results);
        }

        if (results.isEmpty()) {
            recyclerViewSearchResults.setVisibility(View.GONE);
            emptySearchView.setVisibility(View.VISIBLE);


            if (textViewEmptySearch != null) {
                textViewEmptySearch.setText("No messages found for \"" + searchText + "\"");
            }

            // Show toast
            Toast.makeText(this, "No messages found", Toast.LENGTH_SHORT).show();
        } else {
            // Show results
            recyclerViewSearchResults.setVisibility(View.VISIBLE);
            emptySearchView.setVisibility(View.GONE);

            // Show toast with result count
            Toast.makeText(this, "Found " + results.size() + " message(s)", Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshSearchResults() {
        if (!currentSearchQuery.isEmpty()) {
            Log.d(TAG, "Refreshing search for: " + currentSearchQuery);
            List<Message> searchResults = databaseHelper.searchMessages(currentSearchQuery);
            updateSearchResults(searchResults, currentSearchQuery);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(TAG, "SearchActivity resumed");

        refreshSearchResults();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
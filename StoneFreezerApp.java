// yokoso

// save this file in a folder before compiling cuz there's like 40ish classes
// that will be created on compile. not to mention the csv files that'll be
// created aswell
import java.awt.*;
import java.awt.event.*;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.table.*;
public class StoneFreezerApp {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            new MainWindow().setVisible(true);
        });
    }
}
// ==========================================
// 1. CUSTOM EXCEPTIONS
// ==========================================
@SuppressWarnings("serial")
class InvalidDateException extends Exception {
    public InvalidDateException(String message) { super(message); }
}
@SuppressWarnings("serial")
class ItemNotFoundException extends Exception {
    public ItemNotFoundException(String message) { super(message); }
}
@SuppressWarnings("serial")
class InsufficientQuantityException extends Exception {
    public InsufficientQuantityException(String message) { super(message); }
}
@SuppressWarnings("serial")
class DataFileException extends Exception {
    public DataFileException(String message, Throwable cause) { super(message, cause); }
    public DataFileException(String message) { super(message); }
}
// ==========================================
// 2. ENUMS, INTERFACES & RECORDS
// ==========================================
enum Storage { FRIDGE, FREEZER, PANTRY }
enum Category { DAIRY, PRODUCE, MEAT, SEAFOOD, BAKERY, PACKAGED }
enum Status { FRESH, EXPIRING_SOON, EXPIRED }
enum Unit {
    G(1), KG(1000), ML(1), L(1000), PCS(1);
    private final double factor;
    Unit(double factor) { this.factor = factor; }
    public double toBase(double qty) { return qty * factor; }
    public double fromBase(double baseQty) { return baseQty / factor; }
    public boolean isCompatible(Unit other) {
        if (this == PCS || other == PCS) return this == other;
        boolean mass = (this == G || this == KG);
        boolean otherMass = (other == G || other == KG);
        return mass == otherMass;
    }
}
enum Outcome { EATEN, WASTED }
interface Expirable {
    int daysLeft();
    Status getStatus(int soonThreshold);
}
interface Freezable {
    boolean canFreeze();
    int getFrozenShelfLifeDays();
}
interface DataStore {
    void saveAll(Inventory inv, WasteTracker tracker) throws DataFileException;
    void loadAll(Inventory inv, WasteTracker tracker) throws DataFileException;
}
record WasteRecord(
        String itemName, Category category, double quantity,
        Unit unit, double cost, LocalDate date, Outcome outcome) {
    public String toCsv() {
        return String.join(",", itemName.replace(",", " "), category.name(),
                String.valueOf(quantity), unit.name(), String.valueOf(cost),
                date.toString(), outcome.name());
    }
    public static WasteRecord fromCsv(String line) {
        String[] p = line.split(",");
        return new WasteRecord(p[0], Category.valueOf(p[1]), Double.parseDouble(p[2]),
                Unit.valueOf(p[3]), Double.parseDouble(p[4]), LocalDate.parse(p[5]), Outcome.valueOf(p[6]));
    }
}
// ==========================================
// 3. FOOD MODEL & FACTORY PATTERN
// ==========================================
abstract class FoodItem implements Expirable {
    private final String id;
    private String name;
    private final Category category;
    private double quantity;
    private Unit unit;
    private LocalDate purchaseDate;
    private LocalDate expiryDate;
    private Storage storage;
    private double price;
    protected FoodItem(String id, String name, Category category, double quantity, Unit unit,
                       LocalDate purchaseDate, LocalDate expiryDate, Storage storage, double price) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.quantity = quantity;
        this.unit = unit;
        this.purchaseDate = purchaseDate;
        this.expiryDate = expiryDate;
        this.storage = storage;
        this.price = price;
    }
    public abstract int getDefaultShelfLife(Storage s);
    @Override
    public int daysLeft() {
        return (int) ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);
    }
    @Override
    public Status getStatus(int soonThreshold) {
        int left = daysLeft();
        if (left < 0) return Status.EXPIRED;
        if (left <= soonThreshold) return Status.EXPIRING_SOON;
        return Status.FRESH;
    }
    public void use(double amount) throws InsufficientQuantityException {
        if (Double.isNaN(amount) || amount <= 0 || amount > quantity + 1e-6) {
            throw new InsufficientQuantityException("Not enough " + name + " (available: " + quantity + " " + unit + ")");
        }
        quantity = Math.max(0, quantity - amount);
    }
    public boolean isEmpty() { return quantity <= 1e-6; }
    public String toCsv() {
        return String.join(",", id, name.replace(",", " "), category.name(),
                String.valueOf(quantity), unit.name(), purchaseDate.toString(),
                expiryDate.toString(), storage.name(), String.valueOf(price));
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Category getCategory() { return category; }
    public double getQuantity() { return quantity; }
    public void setQuantity(double quantity) { this.quantity = quantity; }
    public Unit getUnit() { return unit; }
    public void setUnit(Unit unit) { this.unit = unit; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public Storage getStorage() { return storage; }
    public void setStorage(Storage storage) { this.storage = storage; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }
}
class Dairy extends FoodItem implements Freezable {
    public Dairy(String id, String name, double qty, Unit unit, LocalDate purchase, LocalDate expiry, Storage storage, double price) {
        super(id, name, Category.DAIRY, qty, unit, purchase, expiry, storage, price);
    }
    @Override public int getDefaultShelfLife(Storage s) {
        return switch (s) { case FRIDGE -> 7; case FREEZER -> 90; case PANTRY -> 1; };
    }
    @Override public boolean canFreeze() { return getStorage() != Storage.FREEZER; }
    @Override public int getFrozenShelfLifeDays() { return getDefaultShelfLife(Storage.FREEZER); }
}
class Produce extends FoodItem implements Freezable {
    public Produce(String id, String name, double qty, Unit unit, LocalDate purchase, LocalDate expiry, Storage storage, double price) {
        super(id, name, Category.PRODUCE, qty, unit, purchase, expiry, storage, price);
    }
    @Override public int getDefaultShelfLife(Storage s) {
        return switch (s) { case FRIDGE -> 7; case FREEZER -> 180; case PANTRY -> 5; };
    }
    @Override public boolean canFreeze() { return getStorage() != Storage.FREEZER; }
    @Override public int getFrozenShelfLifeDays() { return getDefaultShelfLife(Storage.FREEZER); }
}
class Meat extends FoodItem implements Freezable {
    public Meat(String id, String name, double qty, Unit unit, LocalDate purchase, LocalDate expiry, Storage storage, double price) {
        super(id, name, Category.MEAT, qty, unit, purchase, expiry, storage, price);
    }
    @Override public int getDefaultShelfLife(Storage s) {
        return switch (s) { case FRIDGE -> 3; case FREEZER -> 120; case PANTRY -> 0; };
    }
    @Override public boolean canFreeze() { return getStorage() != Storage.FREEZER; }
    @Override public int getFrozenShelfLifeDays() { return getDefaultShelfLife(Storage.FREEZER); }
}
class Seafood extends FoodItem implements Freezable {
    public Seafood(String id, String name, double qty, Unit unit, LocalDate purchase, LocalDate expiry, Storage storage, double price) {
        super(id, name, Category.SEAFOOD, qty, unit, purchase, expiry, storage, price);
    }
    @Override public int getDefaultShelfLife(Storage s) {
        return switch (s) { case FRIDGE -> 2; case FREEZER -> 90; case PANTRY -> 0; };
    }
    @Override public boolean canFreeze() { return getStorage() != Storage.FREEZER; }
    @Override public int getFrozenShelfLifeDays() { return getDefaultShelfLife(Storage.FREEZER); }
}
class Bakery extends FoodItem implements Freezable {
    public Bakery(String id, String name, double qty, Unit unit, LocalDate purchase, LocalDate expiry, Storage storage, double price) {
        super(id, name, Category.BAKERY, qty, unit, purchase, expiry, storage, price);
    }
    @Override public int getDefaultShelfLife(Storage s) {
        return switch (s) { case FRIDGE -> 7; case FREEZER -> 90; case PANTRY -> 4; };
    }
    @Override public boolean canFreeze() { return getStorage() != Storage.FREEZER; }
    @Override public int getFrozenShelfLifeDays() { return getDefaultShelfLife(Storage.FREEZER); }
}
class Packaged extends FoodItem {
    public Packaged(String id, String name, double qty, Unit unit, LocalDate purchase, LocalDate expiry, Storage storage, double price) {
        super(id, name, Category.PACKAGED, qty, unit, purchase, expiry, storage, price);
    }
    @Override public int getDefaultShelfLife(Storage s) {
        return switch (s) { case FRIDGE -> 30; case FREEZER -> 180; case PANTRY -> 365; };
    }
}
class ItemFactory {
    public static FoodItem create(Category category, String name, double qty, Unit unit,
                                  LocalDate purchaseDate, Storage storage, double price) throws InvalidDateException {
        FoodItem temp = build(UUID.randomUUID().toString().substring(0, 8),
                category, name, qty, unit, purchaseDate, purchaseDate, storage, price);
        LocalDate autoExpiry = purchaseDate.plusDays(temp.getDefaultShelfLife(storage));
        return createWithExpiry(category, name, qty, unit, purchaseDate, autoExpiry, storage, price);
    }
    public static FoodItem createWithExpiry(Category category, String name, double qty, Unit unit,
                                            LocalDate purchaseDate, LocalDate expiryDate,
                                            Storage storage, double price) throws InvalidDateException {
        if (expiryDate.isBefore(purchaseDate)) {
            throw new InvalidDateException("Expiry date (" + expiryDate + ") cannot be before purchase date (" + purchaseDate + ").");
        }
        String id = UUID.randomUUID().toString().substring(0, 8);
        return build(id, category, name, qty, unit, purchaseDate, expiryDate, storage, price);
    }
    public static FoodItem fromCsv(String line) {
        String[] p = line.split(",");
        return build(p[0], Category.valueOf(p[2]), p[1], Double.parseDouble(p[3]),
                Unit.valueOf(p[4]), LocalDate.parse(p[5]), LocalDate.parse(p[6]),
                Storage.valueOf(p[7]), Double.parseDouble(p[8]));
    }
    private static FoodItem build(String id, Category cat, String name, double qty, Unit unit,
                                  LocalDate purchase, LocalDate expiry, Storage storage, double price) {
        return switch (cat) {
            case DAIRY    -> new Dairy(id, name, qty, unit, purchase, expiry, storage, price);
            case PRODUCE  -> new Produce(id, name, qty, unit, purchase, expiry, storage, price);
            case MEAT     -> new Meat(id, name, qty, unit, purchase, expiry, storage, price);
            case SEAFOOD  -> new Seafood(id, name, qty, unit, purchase, expiry, storage, price);
            case BAKERY   -> new Bakery(id, name, qty, unit, purchase, expiry, storage, price);
            case PACKAGED -> new Packaged(id, name, qty, unit, purchase, expiry, storage, price);
        };
    }
}
// ==========================================
// 4. LOGIC
// ==========================================
class Inventory {
    private final List<FoodItem> items = new ArrayList<>();
    public void add(FoodItem item) { items.add(item); }
    public void clear() { items.clear(); }
    public List<FoodItem> getAll() { return Collections.unmodifiableList(items); }
    public FoodItem getById(String id) throws ItemNotFoundException {
        return items.stream()
                .filter(i -> i.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ItemNotFoundException("Item not found: " + id));
    }
    public List<FoodItem> filter(String query, Storage storage, Category category,
                                 Status status, int soonThreshold, boolean useFirst) {
        String q = query == null ? "" : query.trim().toLowerCase();
        var stream = items.stream()
                .filter(i -> q.isEmpty() || i.getName().toLowerCase().contains(q))
                .filter(i -> storage == null || i.getStorage() == storage)
                .filter(i -> category == null || i.getCategory() == category)
                .filter(i -> status == null || i.getStatus(soonThreshold) == status);
        if (useFirst) {
            stream = stream.sorted(Comparator.comparing(FoodItem::getExpiryDate));
        }
        return stream.collect(Collectors.toList());
    }
    public List<FoodItem> getExpiringSoon(int days) {
        return items.stream()
                .filter(i -> i.daysLeft() >= 0 && i.daysLeft() <= days)
                .sorted(Comparator.comparing(FoodItem::getExpiryDate))
                .toList();
    }
    public void consume(String id, double amount, WasteTracker tracker)
            throws ItemNotFoundException, InsufficientQuantityException {
        FoodItem item = getById(id);
        double before = item.getQuantity();
        item.use(amount); // validates the amount (throws if invalid) before anything else
        double used = Math.min(amount, before);
        double usedCost = before > 1e-6 ? item.getPrice() * (used / before) : 0;
        item.setPrice(Math.max(0, item.getPrice() - usedCost));
        tracker.log(new WasteRecord(item.getName(), item.getCategory(), used,
                item.getUnit(), usedCost, LocalDate.now(), Outcome.EATEN));
        if (item.isEmpty()) items.remove(item);
    }
    public void discard(String id, WasteTracker tracker) throws ItemNotFoundException {
        FoodItem item = getById(id);
        tracker.log(new WasteRecord(item.getName(), item.getCategory(), item.getQuantity(),
                item.getUnit(), item.getPrice(), LocalDate.now(), Outcome.WASTED));
        items.remove(item);
    }
    public void freezeItem(String id) throws ItemNotFoundException {
        FoodItem item = getById(id);
        if (!(item instanceof Freezable f) || !f.canFreeze()) {
            throw new IllegalStateException(item.getName() + " cannot be frozen.");
        }
        if (item.daysLeft() < 0) {
            throw new IllegalStateException(item.getName() + " is already expired and cannot be frozen.");
        }
        item.setStorage(Storage.FREEZER);
        item.setExpiryDate(LocalDate.now().plusDays(f.getFrozenShelfLifeDays()));
    }
}
class WasteTracker {
    private final List<WasteRecord> records = new ArrayList<>();
    public void log(WasteRecord record) { records.add(record); }
    public void clear() { records.clear(); }
    public List<WasteRecord> getRecords() { return Collections.unmodifiableList(records); }
    public long getEatenCount() {
        return records.stream().filter(r -> r.outcome() == Outcome.EATEN).count();
    }
    public long getWastedCount() {
        return records.stream().filter(r -> r.outcome() == Outcome.WASTED).count();
    }
    public double getTotalWastedCost() {
        return records.stream()
                .filter(r -> r.outcome() == Outcome.WASTED)
                .mapToDouble(WasteRecord::cost)
                .sum();
    }
    public Map<Category, Double> getWasteByCategory() {
        return records.stream()
                .filter(r -> r.outcome() == Outcome.WASTED)
                .collect(Collectors.groupingBy(WasteRecord::category,
                        Collectors.summingDouble(WasteRecord::cost)));
    }
    public String getWorstCategory() {
        return getWasteByCategory().entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> e.getKey() + String.format(" ($%.2f)", e.getValue()))
                .orElse("None");
    }
    public Map<YearMonth, Double> getMonthlyTotals() {
        return records.stream()
                .filter(r -> r.outcome() == Outcome.WASTED)
                .collect(Collectors.groupingBy(r -> YearMonth.from(r.date()),
                        TreeMap::new, Collectors.summingDouble(WasteRecord::cost)));
    }
}
// ==========================================
// 5. FILE STORAGE
// ==========================================
class FileDataStore implements DataStore {
    private final Path invPath = Path.of("inventory.csv");
    private final Path wastePath = Path.of("waste.csv");
    @Override
    public void saveAll(Inventory inv, WasteTracker tracker) throws DataFileException {
        try {
            List<String> invLines = inv.getAll().stream().map(FoodItem::toCsv).toList();
            Files.write(invPath, invLines);
            List<String> wasteLines = tracker.getRecords().stream().map(WasteRecord::toCsv).toList();
            Files.write(wastePath, wasteLines);
        } catch (IOException e) {
            throw new DataFileException("Failed to save data files.", e);
        }
    }
    @Override
    public void loadAll(Inventory inv, WasteTracker tracker) throws DataFileException {
        StringBuilder problems = new StringBuilder();
        inv.clear();
        tracker.clear();
        try {
            loadLines(invPath, "inventory", problems, line -> inv.add(ItemFactory.fromCsv(line)));
            loadLines(wastePath, "waste", problems, line -> tracker.log(WasteRecord.fromCsv(line)));
        } catch (IOException e) {
            throw new DataFileException("Failed to load CSV data files.", e);
        }
        if (!problems.isEmpty()) {
            throw new DataFileException("Some saved data could not be read and was skipped "
                    + "(the original file was kept as a .bak copy):\n" + problems.toString().trim());
        }
    }

    private void loadLines(Path path, String label, StringBuilder problems,
                           java.util.function.Consumer<String> handler) throws IOException {
        if (!Files.exists(path)) return;
        boolean bad = false;
        List<String> lines = Files.readAllLines(path);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) continue;
            try {
                handler.accept(line);
            } catch (RuntimeException e) {
                bad = true;
                problems.append(label).append(" line ").append(i + 1).append(": ")
                        .append(e.getClass().getSimpleName()).append("\n");
            }
        }
        if (bad) backup(path);
    }

    private void backup(Path path) {
        try {
            Files.copy(path, Path.of(path.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // best effort only
        }
    }
}
// ==========================================
// 6. SWING USER INTERFACE
// ==========================================
@SuppressWarnings("serial")
class MainWindow extends JFrame {
    private final Inventory inventory = new Inventory();
    private final WasteTracker tracker = new WasteTracker();
    private final DataStore dataStore = new FileDataStore();
    private final InventoryPanel inventoryPanel;
    private final ReportPanel reportPanel;
    public MainWindow() {
        super("Stone Freezer - Smart Kitchen & Waste Tracker");
        setSize(950, 620);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        try {
            dataStore.loadAll(inventory, tracker);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, String.valueOf(ex.getMessage()), "Load Warning", JOptionPane.WARNING_MESSAGE);
        }
        inventoryPanel = new InventoryPanel(this, inventory, tracker, this::refreshAll);
        reportPanel = new ReportPanel(tracker);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Inventory", inventoryPanel);
        tabs.addTab("Waste Report", reportPanel);
        add(tabs);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                try {
                    dataStore.saveAll(inventory, tracker);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainWindow.this, ex.getMessage(), "Save Error", JOptionPane.ERROR_MESSAGE);
                }
                dispose();
                System.exit(0);
            }
        });
        refreshAll();
        showStartupAlert();
    }
    private void refreshAll() {
        inventoryPanel.refresh();
        reportPanel.refresh();
    }
    private void showStartupAlert() {
        int threshold = inventoryPanel.getSoonThreshold();
        List<FoodItem> soon = inventory.getExpiringSoon(threshold);
        if (!soon.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    soon.size() + " item(s) expire in the next " + threshold + " days!",
                    "Expiry Alert", JOptionPane.INFORMATION_MESSAGE);
        }
    }
}
@SuppressWarnings("serial")
class AddItemDialog extends JDialog {
    private FoodItem resultItem;
    private final JTextField nameField = new JTextField(15);
    private final JComboBox<Category> categoryBox = new JComboBox<>(Category.values());
    private final JTextField qtyField = new JTextField("1", 6);
    private final JComboBox<Unit> unitBox = new JComboBox<>(Unit.values());
    private final JComboBox<Storage> storageBox = new JComboBox<>(Storage.values());
    private final JTextField purchaseField = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField expiryField = new JTextField(10);
    private final JTextField priceField = new JTextField("0.00", 8);
    public AddItemDialog(Frame owner, FoodItem existing) {
        super(owner, existing == null ? "Add Food Item" : "Edit Food Item", true);
        setLayout(new BorderLayout(10, 10));
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        form.add(new JLabel("Name:"));          form.add(nameField);
        form.add(new JLabel("Category:"));      form.add(categoryBox);
        form.add(new JLabel("Quantity:"));      form.add(qtyField);
        form.add(new JLabel("Unit:"));          form.add(unitBox);
        form.add(new JLabel("Storage:"));       form.add(storageBox);
        form.add(new JLabel("Purchase Date:")); form.add(purchaseField);
        form.add(new JLabel("Expiry Date:"));   form.add(expiryField);
        form.add(new JLabel("Price ($):"));     form.add(priceField);
        if (existing != null) {
            nameField.setText(existing.getName());
            categoryBox.setSelectedItem(existing.getCategory());
            categoryBox.setEnabled(false);
            qtyField.setText(String.valueOf(existing.getQuantity()));
            unitBox.setSelectedItem(existing.getUnit());
            storageBox.setSelectedItem(existing.getStorage());
            purchaseField.setText(existing.getPurchaseDate().toString());
            expiryField.setText(existing.getExpiryDate().toString());
            priceField.setText(String.valueOf(existing.getPrice()));
        } else {
            updateAutoExpiry();
        }
        categoryBox.addActionListener(e -> updateAutoExpiry());
        storageBox.addActionListener(e -> updateAutoExpiry());
        JButton saveBtn = new JButton("Save");
        JButton cancelBtn = new JButton("Cancel");
        JPanel buttons = new JPanel();
        buttons.add(saveBtn);
        buttons.add(cancelBtn);
        saveBtn.addActionListener(e -> onSave(existing));
        cancelBtn.addActionListener(e -> dispose());
        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }
    private void updateAutoExpiry() {
        try {
            LocalDate purchase = LocalDate.parse(purchaseField.getText().trim());
            FoodItem temp = ItemFactory.create((Category) categoryBox.getSelectedItem(),
                    "temp", 1, Unit.PCS, purchase, (Storage) storageBox.getSelectedItem(), 0);
            expiryField.setText(temp.getExpiryDate().toString());
        } catch (Exception ignored) {}
    }
    private void onSave(FoodItem existing) {
        try {
            String name = nameField.getText().trim();
            if (name.isEmpty()) throw new IllegalArgumentException("Item name is required.");
            double qty = Double.parseDouble(qtyField.getText().trim());
            double price = Double.parseDouble(priceField.getText().trim());
            if (!Double.isFinite(qty) || qty <= 0) throw new IllegalArgumentException("Quantity must be a positive number.");
            if (!Double.isFinite(price) || price < 0) throw new IllegalArgumentException("Price cannot be negative.");
            LocalDate purchase = LocalDate.parse(purchaseField.getText().trim());
            LocalDate expiry = LocalDate.parse(expiryField.getText().trim());
            if (existing != null) {
                if (expiry.isBefore(purchase)) throw new InvalidDateException("Expiry date cannot be before purchase date.");
                existing.setName(name);
                existing.setQuantity(qty);
                existing.setUnit((Unit) unitBox.getSelectedItem());
                existing.setStorage((Storage) storageBox.getSelectedItem());
                existing.setPurchaseDate(purchase);
                existing.setExpiryDate(expiry);
                existing.setPrice(price);
                resultItem = existing;
            } else {
                resultItem = ItemFactory.createWithExpiry(
                        (Category) categoryBox.getSelectedItem(), name, qty,
                        (Unit) unitBox.getSelectedItem(), purchase, expiry,
                        (Storage) storageBox.getSelectedItem(), price);
            }
            dispose();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    public FoodItem getResultItem() { return resultItem; }
}
@SuppressWarnings("serial")
class InventoryPanel extends JPanel {
    private final Frame owner;
    private final Inventory inventory;
    private final WasteTracker tracker;
    private final Runnable onDataChanged;
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JTextField searchField = new JTextField(12);
    private final JComboBox<Object> storageFilter = new JComboBox<>();
    private final JComboBox<Object> categoryFilter = new JComboBox<>();
    private final JComboBox<Object> statusFilter = new JComboBox<>();
    private final JCheckBox useFirstBox = new JCheckBox("Use First");
    private final JSpinner thresholdSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 30, 1));
    private List<FoodItem> displayedItems = List.of();
    public InventoryPanel(Frame owner, Inventory inventory, WasteTracker tracker, Runnable onDataChanged) {
        this.owner = owner;
        this.inventory = inventory;
        this.tracker = tracker;
        this.onDataChanged = onDataChanged;
        setLayout(new BorderLayout(8, 8));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        storageFilter.addItem("All Locations");
        for (Storage s : Storage.values()) storageFilter.addItem(s);
        categoryFilter.addItem("All Categories");
        for (Category c : Category.values()) categoryFilter.addItem(c);
        statusFilter.addItem("All Statuses");
        for (Status st : Status.values()) statusFilter.addItem(st);
        top.add(new JLabel("Search:")); top.add(searchField);
        top.add(storageFilter); top.add(categoryFilter); top.add(statusFilter);
        top.add(useFirstBox);
        top.add(new JLabel("Soon (days):")); top.add(thresholdSpinner);
        searchField.addActionListener(e -> refresh());
        storageFilter.addActionListener(e -> refresh());
        categoryFilter.addActionListener(e -> refresh());
        statusFilter.addActionListener(e -> refresh());
        useFirstBox.addActionListener(e -> refresh());
        thresholdSpinner.addChangeListener(e -> onDataChanged.run());
        String[] cols = {"Name", "Category", "Qty", "Storage", "Expiry", "Days Left", "Status", "Price ($)"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                if (!sel && r < displayedItems.size()) {
                    Status st = displayedItems.get(r).getStatus(getSoonThreshold());
                    comp.setBackground(switch (st) {
                        case FRESH         -> new Color(212, 245, 212);
                        case EXPIRING_SOON -> new Color(255, 248, 196);
                        case EXPIRED       -> new Color(255, 210, 210);
                    });
                    comp.setForeground(Color.BLACK);
                }
                return comp;
            }
        });
        JPanel bottom = new JPanel();
        JButton addBtn = new JButton("Add");
        JButton editBtn = new JButton("Edit");
        JButton consumeBtn = new JButton("Consume");
        JButton discardBtn = new JButton("Discard");
        JButton freezeBtn = new JButton("Freeze it!");
        bottom.add(addBtn); bottom.add(editBtn); bottom.add(consumeBtn); bottom.add(discardBtn); bottom.add(freezeBtn);
        addBtn.addActionListener(e -> {
            AddItemDialog dlg = new AddItemDialog(owner, null);
            dlg.setVisible(true);
            if (dlg.getResultItem() != null) {
                inventory.add(dlg.getResultItem());
                onDataChanged.run();
            }
        });
        editBtn.addActionListener(e -> {
            FoodItem item = getSelected();
            if (item == null) return;
            AddItemDialog dlg = new AddItemDialog(owner, item);
            dlg.setVisible(true);
            onDataChanged.run();
        });
        consumeBtn.addActionListener(e -> {
            FoodItem item = getSelected();
            if (item == null) return;
            String input = JOptionPane.showInputDialog(this,
                    "Amount to consume (" + item.getUnit() + "):", item.getQuantity());
            if (input == null) return;
            try {
                inventory.consume(item.getId(), Double.parseDouble(input), tracker);
                onDataChanged.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        discardBtn.addActionListener(e -> {
            FoodItem item = getSelected();
            if (item == null) return;
            try {
                inventory.discard(item.getId(), tracker);
                onDataChanged.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        freezeBtn.addActionListener(e -> {
            FoodItem item = getSelected();
            if (item == null) return;
            try {
                inventory.freezeItem(item.getId());
                JOptionPane.showMessageDialog(this, item.getName() + " moved to FREEZER!");
                onDataChanged.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot Freeze", JOptionPane.WARNING_MESSAGE);
            }
        });
        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }
    public int getSoonThreshold() { return (int) thresholdSpinner.getValue(); }
    private FoodItem getSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedItems.size()) {
            JOptionPane.showMessageDialog(this, "Select an item first.");
            return null;
        }
        return displayedItems.get(row);
    }
    public void refresh() {
        Storage s = storageFilter.getSelectedItem() instanceof Storage st ? st : null;
        Category c = categoryFilter.getSelectedItem() instanceof Category cat ? cat : null;
        Status st = statusFilter.getSelectedItem() instanceof Status stat ? stat : null;
        displayedItems = inventory.filter(searchField.getText(), s, c, st, getSoonThreshold(), useFirstBox.isSelected());
        tableModel.setRowCount(0);
        for (FoodItem i : displayedItems) {
            tableModel.addRow(new Object[]{
                    i.getName(), i.getCategory(), i.getQuantity() + " " + i.getUnit(),
                    i.getStorage(), i.getExpiryDate(), i.daysLeft(),
                    i.getStatus(getSoonThreshold()), String.format("%.2f", i.getPrice())
            });
        }
    }
}
@SuppressWarnings("serial")
class ReportPanel extends JPanel {
    private final WasteTracker tracker;
    private final JTextArea reportArea = new JTextArea();
    public ReportPanel(WasteTracker tracker) {
        this.tracker = tracker;
        setLayout(new BorderLayout(8, 8));
        reportArea.setEditable(false);
        reportArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        reportArea.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        add(new JScrollPane(reportArea), BorderLayout.CENTER);
    }
    public void refresh() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== STONE FREEZER WASTE REPORT ===\n\n");
        sb.append("Items Eaten:       ").append(tracker.getEatenCount()).append("\n");
        sb.append("Items Wasted:      ").append(tracker.getWastedCount()).append("\n");
        sb.append(String.format("Total Money Lost:  $%.2f\n", tracker.getTotalWastedCost()));
        sb.append("Worst Category:    ").append(tracker.getWorstCategory()).append("\n\n");
        sb.append("--- Waste by Category ---\n");
        tracker.getWasteByCategory().forEach((cat, cost) ->
                sb.append(String.format("%-12s : $%.2f\n", cat, cost)));
        sb.append("\n--- Monthly Waste Totals ---\n");
        tracker.getMonthlyTotals().forEach((ym, cost) ->
                sb.append(String.format("%-12s : $%.2f\n", ym, cost)));
        reportArea.setText(sb.toString());
    }
}

# StoneFreezer

A Java Swing desktop application for tracking kitchen groceries, reducing food waste with color-coded freshness alerts, freezing eligible perishables to extend shelf life, and reporting consumption vs. waste costs.

## Key Features
- **Full CRUD & Filtering:** Add, edit, search, filter, sort ("Use First"), consume, discard, and freeze items.
- **Freshness Alerts:** Color-coded `JTable` rows (`FRESH`, `EXPIRING_SOON`, `EXPIRED`) with a configurable warning window.
- **OOP Architecture:** 4-layer design using `abstract class FoodItem`, `Freezable` / `Expirable` / `DataStore` interfaces, `ItemFactory`, and custom checked exceptions.
- **CSV Persistence:** Java NIO file storage (`inventory.csv`, `waste.csv`) with automatic `.bak` backups if corrupted lines are encountered.

## How to Run
Requires Java 17 or newer:

```bash
javac StoneFreezerApp.java
java StoneFreezerApp
```

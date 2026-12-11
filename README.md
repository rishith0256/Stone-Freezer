# StoneFreezer

A Java app (implemented using Swing) that allows users to manage their kitchen inventory (groceries) easily.
Allows users to track waste and better manage groceries.

## Key Features
- **Full Control of Inventory:** Add, edit, search, filter, sort ("Use First"), consume, discard, and freeze items.
- **Alerts:** "Freshness" of items are color coded: Green, Yellow, Red. If red, upon app launch you will be notified of item(s) expiring soon (within the next 5 days).
- **CSV Persistence:** Java NIO file storage (`inventory.csv`, `waste.csv`) with automatic `.bak` backups if corrupted lines are encountered.
- **Waste Tracker:** Displays number of items consumed, and items discarded. Shows which category has the most discarded, and how much money lost (if applicable).

## How to Run
Requires Java 17 or newer:

```bash
javac StoneFreezerApp.java
java StoneFreezerApp
```
Note: It is advised to put it (`StoneFreezerApp.java`) in a dedicated folder before compiling, as upon compilation, around 40ish .class files will be created.

You may use the provided csv files as sample data. Simply download it and put it in the same directory as `StoneFreezerApp.java`.

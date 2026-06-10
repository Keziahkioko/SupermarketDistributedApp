# Supermarket Distributed App

A comprehensive Android application for a distributed supermarket system, featuring real-time inventory management, sales reporting, and integrated M-Pesa payments.

## Features

### 🛒 Customer App
- **User Authentication:** Secure registration and login powered by Firebase Authentication.
- **Multi-Branch Shopping:** Browse products available in different branches (Nairobi HQ, Kisumu, Mombasa, Nakuru, and Eldoret).
- **Real-time Availability:** Automatic stock checks before any purchase to ensure items are in stock.
- **M-Pesa Integration:** Seamless payment processing using Safaricom's Daraja API (STK Push).
- **Order Tracking:** Instant recording of transactions and automated stock updates.

### 📊 Admin Dashboard
- **Inventory Monitoring:** Live view of stock levels across all branches with visual indicators (Low stock alerts, Out of stock).
- **Restocking System:** Easy-to-use interface for updating inventory levels for specific branches and products.
- **Sales Reporting:** Detailed, hierarchical reports showing revenue and units sold per branch and per product.
- **Grand Totals:** Real-time calculation of total revenue and total units sold across the entire supermarket network.

## Technology Stack
- **Language:** Java
- **Backend:** Firebase (Firestore & Authentication)
- **Networking:** Retrofit 2 & OkHttp (for M-Pesa API integration)
- **Payment Gateway:** Safaricom Daraja API
- **UI Components:** Material Design, Spinners, AlertDialogs

## Setup & Installation

### Prerequisites
- Android Studio Flamingo or newer.
- A Firebase project.
- Safaricom Daraja API credentials (Consumer Key and Consumer Secret).

### Configuration
1. **Firebase Setup:**
   - Create a project on the [Firebase Console](https://console.firebase.google.com/).
   - Add an Android app with the package name `com.example.supermarket`.
   - Download the `google-services.json` file and place it in the `app/` directory.
   - Enable **Email/Password** Authentication.
   - Initialize **Cloud Firestore** and set up the following collections:
     - `inventory`: Document IDs should follow the format `BranchName_DrinkName` (e.g., `Nairobi HQ_Coca Cola`) with a numeric field `count`.
     - `orders`: Will store transaction records automatically.

2. **M-Pesa Integration:**
   - Open `MpesaHelper.java`.
   - Replace `CONSUMER_KEY` and `CONSUMER_SECRET` with your credentials from the [Daraja Portal](https://developer.safaricom.co.ke/).

3. **Build and Run:**
   - Sync the project with Gradle files.
   - Run the app on an emulator or physical device.

## Project Structure
- `MainActivity.java`: Entry point for login.
- `RegisterActivity.java`: User registration.
- `CustomerDashboardActivity.java`: Main shopping interface for customers.
- `AdminDashboardActivity.java`: Inventory and sales management for admins.
- `MpesaHelper.java`: Logic for handling Daraja API authentication and STK Push.

---
*Developed as a demonstration of a distributed system with real-time database synchronization.*
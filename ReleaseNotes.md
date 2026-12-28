# Release 1.41.7

### 🐛 Bug Fixes

- Fix login failing in TU/RU because the discovery document no longer provides the pairing endpoints

# Release 1.41.6

### 🐛 Bug Fixes

- Fix the app crashing on start on Android 9 and 10 because of an unsupported biometric prompt configuration

# Release 1.41.5

### ✨ New Features

- Select several message threads at once to hide them, with the total number of selected threads shown

### 🐛 Bug Fixes

- Show "Abholcode erhalten" as the title of pickup code messages and remove the redundant ready-for-pickup text
- Accept `-`, `'` and `/` as separators in phone numbers when ordering, as the validation hint describes
- Keep the keyboard open while typing in the message search field
- Remove excessive spacing above the navigation bar in messages
- Show estimated delivery time ranges that cross midnight correctly
- Allow translating pharmacy text that accompanies pickup codes, links, delivery statuses and payment
  information

# Release 1.41.4

### 🐛 Bug Fixes

- Update the org.json library to version 20260719 to address a dependency security finding

# Release 1.41.3

### ✨ New Features

- Add a dialog linking to Android notification settings when medication reminders cannot be enabled
  because app notifications are disabled

### 🐛 Bug Fixes

- Refresh saved pharmacy details with current server data
- Show all favorite pharmacies and fill remaining slots with frequently used pharmacies when there
  are fewer than five favorites
- Keep medication reminder and push notification settings in sync with Android notification permissions
- Update notification guidance and translations
- Update the Bouncy Castle cryptography library to version 1.86 to address dependency security findings

# Release 1.41.2

### ✨ New Features

- Add login-aware pull-to-refresh to the message list, order details and EU message details to download
  new messages for the active profile

### 🐛 Bug Fixes

- Load all communication pages, including when a page contains DiGA messages
- Fix order contact validation, required-field indicators and clear buttons; preserve entered contact
  information and handle the default country correctly
- Correct pharmacy reply grouping, repeated message content and message previews
- Fix delivery status text, estimated delivery formatting and delivery route direction
- Correct translation chip placement and reduce map flickering when scrolling through messages
- Restore missing data in exported invoice PDFs
- Require login before deleting invoices and improve invoice error messages
- Prevent repeated saved-credential login failures by excluding unsupported weak biometric authentication
- Detect NFC changes from Android settings and Quick Settings during card login and card unlocking
- Reduce startup freezes by moving initialization work off the main thread
- Remove extra bullet points from the German data protection text

# Release 1.41.1

### ✨ New Features

- Make the communication version 3 message screens available by default, replacing the previous screens

### 🐛 Bug Fixes

- Include the order ID as the transaction ID in dispense requests and use it to match pharmacy replies
  to the correct order, with fallback matching for older messages
- Show an error instead of crashing when database migration recovery fails

# Release 1.41.0

### ✨ features (3 changes):

- Add communication V3
- Add EU screens in V3
- Enhance intent handling for external authentication and improve app link settings

# Release 1.40.0

### fixed (1 change):

- Fix communication counter

### ⚡ enhancements (3 changes):

- Implement Room migration validation and add comprehensive migration guide
- Remove Huawei AppGallery build configurations and related tasks
- Enhance Nexus repository configuration to support dynamic credential resolution

### ✨ features (5 changes):

- Push activation dialog shown when app is updated
- Display push notification properly and integrate Fachdienst push notification
- Manage registered push devices and handle token lifecycle on logout/deletion
- Update internal messages and strings for push notifications and delivery statuses
- Update default communication version to 1.6 across relevant components

# Release 1.39.0

### fixed (1 change):

- Default communication version for Diga is 1.5

### ⚡ enhancements (4 changes):

- Add deprecation warning for Android 13 and below to show no support in future
- Recommend GiD as the default mode of login
- T-Rezept
- Add Room as the default database for users and prepare code to remove Realm database in future

# Release 1.38.0

### fixed (1 changes):

- NFC activation not detected

### ⚡ enhancements (3 changes):

- Use open source barcode scanning
- Implement pharmacies services for physical features and specialty services
- Prepare app for Google Play’s 16 KB page size compatibility requirement

### improvements (2 change)

- Pharmacy UI redesign implementation
- Deprecation of Android 8

# Release 1.37.0

### fixed (2 changes):

- App can now autostart for faceid
- Check for hardware-backed key-generation before showing asking user to save credentials

### ⚡ enhancements (3 changes):

- Eu instruction screen talkback Infotext issue
- Update UI for debug menu
- Add supported FHIR versions in debug menu as a new section
- Add a11y for mainscreen buttons

### ✨ features (5 changes):

- Update accessibility statement URL in strings.xml
- Krones BKK contact information updated
- Update supported KBV device request versions to include 1.2 + 1.6 workflow changes + 1.1 eu
  profile changes + 1.4 kbv
- Modularize consent feature
- Room database, added as a dependency for the app, works only with debug app builds with flag
  switched on

# Release 1.36.2

### fixed (2 changes)

- Bug fixes
- Accessibility enhancements

### ⚡ enhancements (1 changes):

- Update COUNTRY EXTENSION URL

### improvements (1 change)

- Add light-dark mode selection from settings screen

--- 

# Release 1.35.1

### fixed (2 changes)

- Fixed google map opening issues on non-google devices
- Fixed medication reminder freeze issue

### ⚡ enhancements (3 changes):

- EU Prescription Integration:
    - Add debug flag to enable/disable EU workflow
    - Added EU-messages
    - Eu workflow can be tested in demo mode

### improvements (3 change)

- Adjusted medication reminder behavior (End-of-Pack not auto-applied)
- Updated communication module to FHIR v1.5
- Add support for FHIR version 1.6 on task bundles
- Accessibility improvements

---

# Release 1.34.0

### fixed (3 changes)

- Fixed app crashes during navigation initialization
- Prescription sharing encoding for special characters
- Profile menu and scanned prescription display

### ⚡ enhancements (2 changes):

- Improved pharmacy search with location, service filters, emergency services and special closing
  hours
- Add Bundespolizei
- Centralized biometric authentication error handling

### ✨ features (1 change):

- EU Prescription Integration:
    - Support for EU prescription redeem workflow
    - Consent management from profile settings
    - Dispense parsing and backend integration
    - Demo mode workflow

### improvements (1 change)

- Updated health insurance company name from "BKK ZF & Partner" to "ZF BKK"

---

# Release 1.33.0

### fixed (3 changes)

- scrollbehaviour to the right inputfields on focus
- OrderShippingContact: show multiline in delivery instructions field
- color miss matches in listitems

### ⚡ enhancements (3 changes):

- show security warnings for Android <= 12
- new fhir parsing mechanism
- support for newer fhir versions

### ✨ features (1 change):

- share prescriptions

### improvements (2 changes)

- upgraded more UI-components to use material 3
- added UI-Test enhancements

---

# Release 1.32.0

### fixed (3 changes)

- Password lockout align with ios app
- Fix 3-dot menu for archived digas
- Talkback adjustments

### ⚡ enhancements (4 changes):

- Blur background on showing dialogs
- Help GID PKV Screen information
- PKV Onboarding Drawer is cleaner
- Profile screen has been updated

### ✨ features (3 changes):

- Redeem process made easy, access to redeem screen is faster than before
- Redeem screen with reworked design
- Digas show information from Bfarm

### improvements (2 changes)

- Add database module for next version of database
- Add new module for eu-rezept feature

---

# Release 1.31.0

### fixed (4 changes)

- Save cache pharmacies from fhirvzd
- Show dual pharmacy times
- Paging for prescriptions
- Fix nfc being always on read mode

### ⚡ enhancements (4 changes):

- KBV parsing & show damaged bundles
- Add Gutachter Documentation for Finding A.06
- Add accessibility for maps
- Add link to accessibility

### ✨ features (4 changes):

- Update Onboarding screens
- Add password timeout
- Fallback when insurer information missing
- Offline language translations

---

# Release 1.30.0

### fixed (1 change)

- Bug fixes

### ⚡ enhancements (1 change)

- Infrastructure improvements

### ✨ features (2 change)

- DiGA Integration:
    - Added full support for DiGA (Digitale Gesundheitsanwendungen) prescriptions
    - View and manage your active DiGA prescriptions directly in the app
    - Check real-time redemption status and receive dispense information
    - Securely redeem and delete DiGA prescriptions
- Make FhirVZD as default for pharmacies

### reworked (2 change)

- Parsing FHIR data for Medication dispense and Audit events
- Add new base module app-core to handle all base functionality of the app

---

# Release 1.29.0

### changed (3 changes)

- Send communication dispense requests as 1.4 version
- Update accessibility in settings screen
- Update info-text reply message color

### reworked (1 change)

- Parsing FHIR data for KBV data and communications

### fixed (2 changes)

- Store crashes and ANR issues
- Invoice message preview now shown in message overview

### improvements (2 changes)

- Modularize FHIR parsing, navigation, and trackers
- Infrastructure changes and Fastlane migration

### pre-work (1 change)

- Added FHIR VZD and DiGA download groundwork

---

# Release 1.28.0

### changed (4 changes)

- Message detail and message overview show the latest message
- Sort languages
- Prescription state is checked for ready state before redeeming
- Parsing of prescriptions

### added (2 changes)

- Support for communication reply version 1.4
- Detecting phone number in message detail screen

### internal (1 change)

- Infrastructure / project improvements

### fixed (1 change)

- Bug fixes

---

# Release 1.27.0

### changed (2 changes)

- Main color of the app became darker to allow for more contrast
- Optimized messages

### added (1 change)

- Spanish and Irish are now supported

### internal (1 change)

- Infrastructure / project improvements

### fixed (1 change)

- Bug fixes

### other (1 change)

- UX improvements

---

# Release 1.26.0

### added (3 changes)

- Link to organ donation register in settings
- In-app notification about the latest changes
- Option to have both appPassword and device credentials as login method

### changed (1 change)

- Accessibility overhaul on many screens

### internal (1 change)

- Infrastructure / project improvements

### fixed (1 change)

- Bug fixes

### other (1 change)

- UX improvements

---

# Release 1.25.1

### added (2 changes)

- Saving the credentials of the user when logging in with gID
- No internet hint

### reworked (1 change)

- App login

### fixed (1 change)

- Bug fixes

### internal (1 change)

- Infrastructure / project improvements

### other (1 change)

- UX improvements

---

# Release 1.24.0

### fixed (1 change)

- Bug fixes

### internal (1 change)

- Infrastructure / project improvements

### other (1 change)

- UX improvements

---

# Release 1.23.0

### added (3 changes)

- Help-section for GID usage
- In-app language change for Android 13 and higher
- Profile picture enhancements: stickers, emojis, bitmojis

### fixed (1 change)

- Bug fixes

### internal (1 change)

- Infrastructure / project improvements

### other (1 change)

- UX improvements

---

# Release 1.22.0

### added (2 changes)

- Saving credentials for all devices with hardware-backed keystore
- Redeem from detail view

### reworked (2 changes)

- Refactoring of pharmacy feature
- Refactoring of redeem feature

### fixed (1 change)

- Bug fixes

### other (2 changes)

- URL updates
- UX improvements

---

# Release 1.21.0

### other (1 change)

- Skipped

---

# Release 1.20.0

### reworked (2 changes)

- Refactor of egk card feature
- Partial refactoring of pharmacy feature

### added (2 changes)

- Multi-language support for privacy policy
- Update health insurance contacts

### fixed (1 change)

- Bug fixes

---

# Release 1.19.1

### added (2 changes)

- gID (HealthID) authentication function
- Language settings can now be changed within the app

### other (2 changes)

- UX improvements
- Bug fixes

---

# Release 1.18.1

### changed (1 change)

- Optimized performance

### other (2 changes)

- UX improvements
- Bug fixes

---

# Release 1.17.2

### added (2 changes)

- Demo mode function
- Function to change the name of scanned prescriptions

### changed (1 change)

- Increased minimum SDK version to 26 and build version to 34

### other (2 changes)

- UX improvements
- Bug fixes

---

# Release 1.16.1

### added (1 change)

- Invoice correction function for private health insurance customers

### changed (1 change)

- Optimized performance

### other (2 changes)

- UX improvements
- Bug fixes

---

# Release 1.14.0

### added (1 change)

- Allow devices without NFC to authenticate using 3rd party health insurance apps

### fixed (1 change)

- Lots of bugfixes

---

# Release 1.13.0-RC1

### fixed (1 change)

- Fasttrack authentication with external insurance apps works again

### other (1 change)

- Bugfixes

---

# Release 1.12.1

### added (1 change)

- Redeem prescriptions directly without being authenticated with TI

### fixed (1 change)

- Lots of bugfixes

---

# Release 1.11.0-RC5

### added (1 change)

- Direct redemption of prescription without TI

### fixed (1 change)

- Bugfixes

---

# Release 1.10.0

### added (1 change)

- Began implementation for support of private insurances

### fixed (1 change)

- Bugfixes

---

# Release 1.9.0

### changed (1 change)

- Small refactorings

### fixed (1 change)

- Bugfixes

---

# Release 1.8.0

### changed (1 change)

- Switched to new analytics tool

### fixed (1 change)

- Bugfixes

---

# Release 1.7.0

### added (2 changes)

- New wizard for ordering a healthcard
- Support for new FHIR profile version

### fixed (1 change)

- Lots of bugfixes

---

# Release 1.6.1

### added (3 changes)

- Tooltips
- Maps in pharmacy search
- New order onboarding and new local redeem screen

### changed (3 changes)

- Prescription details
- Switched from SafetyNet to Play Integrity API
- New ML-Kit info screen

### fixed (1 change)

- Several bugfixes

---

# Release 1.4.9

### added (2 changes)

- Pharmacies can be searched for on a map
- New users now get a better onboarding in the app

### fixed (1 change)

- Several bugfixes

---

# Release 1.2.1-SRC

### other (1 change)

- Codebase for SRC review  

# SOFTWARE REQUIREMENTS SPECIFICATION
# VGI – UNIVERSAL VEGETABLE GROWING INTELLIGENCE

**Document Version:** 2.1  
**Project Name:** Vegetable Growing Intelligence (VGI)  
**Document Type:** Master Software Requirements Specification  
**Platform:** Android APK  
**Programming Language:** Java ONLY  
**UI Technology:** XML Layouts  
**Database:** SQLite  
**Architecture:** MVVM + Clean Architecture  
**AI Deployment:** Local On-Device AI  
**AI Hardware:** CPU  
**Operation:** Fully Offline  
**Development Environment:** VS Code + Android Studio  
**Document Date:** December 15, 2026

---

# 1. INTRODUCTION

## 1.1 Purpose

Vegetable Growing Intelligence (VGI) is a universal agricultural intelligence and vegetable cultivation management platform.

The system shall support vegetable production in traditional outdoor farms, commercial greenhouses, high-rise apartments, balconies, rooftops, indoor gardens, vertical farms, hydroponic facilities, aeroponic facilities, container gardens and agricultural research facilities.

The system shall integrate scientific vegetable knowledge, farm management, cultivation planning, environmental monitoring, artificial intelligence, crop-growth simulation, resource management, production planning and economic analysis.

The application shall operate independently without requiring internet access, cloud services or remote servers.

## 1.2 Vision

To create a comprehensive, scientifically informed, offline agricultural intelligence platform that manages vegetable cultivation from seed selection through harvesting and economic evaluation in almost every growing environment.

## 1.3 Main Objectives

1. Support worldwide vegetable species and cultivars.
2. Support all major vegetable-growing environments.
3. Provide scientific vegetable cultivation information.
4. Identify vegetable species through AI image recognition.
5. Identify possible plant diseases and pests.
6. Manage farms, greenhouses and residential gardens.
7. Optimize available growing space.
8. Calculate plant spacing and density.
9. Calculate irrigation and fertilizer requirements.
10. Monitor crop development.
11. Simulate vegetable growth.
12. Predict harvest periods and expected yields.
13. Integrate agricultural sensors.
14. Support greenhouse and indoor automation.
15. Manage hydroponics and aeroponics.
16. Calculate production costs and profitability.
17. Provide agricultural education and simulation.
18. Maintain all essential information locally.
19. Support local backup and recovery.
20. Provide an extensible architecture for future development.

## 1.4 Project Scope

VGI shall support:

- Commercial outdoor vegetable farms.
- Small and family farms.
- Greenhouses.
- High-rise apartment gardens.
- Balconies and terraces.
- Rooftop gardens.
- Indoor gardens.
- Vertical farms.
- Hydroponic cultivation.
- Aeroponic cultivation.
- Container gardens.
- Raised-bed gardens.
- Community gardens.
- Educational gardens.
- Agricultural research facilities.

## 1.5 Definitions

| Term | Meaning |
|---|---|
| VGI | Vegetable Growing Intelligence |
| AI | Artificial Intelligence |
| APK | Android Application Package |
| SQLite | Embedded relational database |
| EC | Electrical Conductivity |
| pH | Acidity or alkalinity |
| DLI | Daily Light Integral |
| NFT | Nutrient Film Technique |
| DWC | Deep Water Culture |
| IPM | Integrated Pest Management |
| MVVM | Model-View-ViewModel |
| CPU | Central Processing Unit |

---

# 2. MANDATORY TECHNOLOGY REQUIREMENTS

## 2.1 Programming Language Policy

Java is the exclusive programming language for Android application development.

Mandatory rules:

1. All Android application source code shall use Java.
2. Kotlin shall not be used.
3. No Kotlin source files shall be included.
4. Android UI shall use XML layouts.
5. Android application logic shall use Java classes.
6. All libraries must provide Java-compatible APIs.
7. All Gradle configuration shall use Groovy syntax.
8. Jetpack Compose shall not be used.
9. All Android modules shall follow Java-compatible development practices.

## 2.2 Technology Stack

### Android Application

- Java.
- Android SDK.
- AndroidX.
- XML Layouts.
- Material Components for Android.
- Android CameraX Java APIs.

### Architecture

- MVVM.
- Clean Architecture.
- Repository Pattern.
- Dependency Injection.
- Modular feature architecture.

### Database

- SQLite.
- SQLiteOpenHelper or Room with Java annotation processing.
- Foreign keys.
- Database migrations.
- Database transactions.
- Full-text search.

### AI and Image Processing

- LiteRT Java API.
- ONNX Runtime Java API where appropriate.
- OpenCV Java API.
- Local image preprocessing.
- Local CPU inference.

### Additional Libraries

- WorkManager Java APIs.
- MPAndroidChart.
- ZXing for QR codes.
- Bluetooth Android APIs.
- USB Serial libraries with Java integration.

### Development Tools

- Visual Studio Code.
- Android Studio.
- Android SDK.
- Gradle with Groovy scripts.
- Git.

### Output

- Android APK.
- Local databases.
- Local AI models.
- Local agricultural datasets.

## 2.3 Technology Restrictions

The following are prohibited:

- Kotlin.
- Jetpack Compose.
- Kotlin DSL.
- Mandatory cloud services.
- Mandatory internet APIs.
- Cloud AI inference.
- Mandatory online authentication.
- Mandatory online licensing.

---

# 3. SYSTEM ARCHITECTURE

## 3.1 Architectural Layers

The system shall contain:

1. Presentation Layer.
2. Application Layer.
3. Domain Layer.
4. Agricultural Intelligence Layer.
5. AI Inference Layer.
6. Sensor Integration Layer.
7. Local Data Layer.
8. Security Layer.
9. Backup and Recovery Layer.

## 3.2 Architecture Principles

- Offline-first.
- Java-only Android development.
- Modular implementation.
- Reusable agricultural business logic.
- Local data ownership.
- Environment-specific configurations.
- On-device AI.
- Hardware extensibility.
- Secure local storage.
- No mandatory cloud dependencies.

## 3.3 Universal Location Hierarchy

Organization
  └── Facility
       └── Cultivation Site
            └── Growing Zone
                 └── Growing Unit
                      └── Planting Batch
                           └── Individual Plant

Examples:

Outdoor farm:
Farm → Field → Plot → Planting Batch → Plant

Greenhouse:
Facility → Greenhouse → Zone → Growing Bed → Plant

Apartment:
Building → Apartment → Balcony → Container → Plant

Rooftop:
Building → Rooftop → Garden Zone → Raised Bed → Plant

Vertical farm:
Facility → Growing Room → Rack → Level → Tray → Plant

Hydroponics:
Facility → Growing Room → Hydroponic System → Channel → Planting Batch

---

# 4. USER MANAGEMENT

## 4.1 Administrator

- Manage local users.
- Configure the application.
- Import agricultural datasets.
- Manage AI models.
- Configure permissions.
- Maintain backups.
- Manage application settings.

## 4.2 Farm Owner

- Manage farms.
- Manage fields.
- Manage production.
- Manage employees.
- Monitor expenses.
- Analyze profitability.

## 4.3 Farmer

- Manage cultivation activities.
- Monitor crop growth.
- Manage irrigation.
- Manage fertilizer applications.
- Record plant diseases.
- Manage harvesting.

## 4.4 Greenhouse Operator

- Manage greenhouse zones.
- Monitor environmental conditions.
- Operate supported equipment.
- Schedule irrigation.
- Manage crop batches.

## 4.5 Apartment Gardener

- Manage balconies.
- Manage containers.
- Select suitable vegetables.
- Calculate plant spacing.
- Monitor indoor conditions.
- Manage watering.

## 4.6 Researcher

- Manage experiments.
- Compare cultivars.
- Record scientific observations.
- Analyze crop growth.
- Generate research reports.

## 4.7 Student

- Study vegetable cultivation.
- Learn plant biology.
- Perform virtual experiments.
- Complete educational activities.

---

# 5. FUNCTIONAL REQUIREMENTS

## FR-001: Dashboard Management

The dashboard shall display:

- Total cultivation locations.
- Total growing area.
- Active growing projects.
- Total vegetable species.
- Active planting batches.
- Crop development stages.
- Environmental conditions.
- Irrigation schedules.
- Fertilizer schedules.
- Disease alerts.
- Upcoming harvests.
- Production statistics.
- Financial summaries.

## FR-002: Universal Environment Management

The application shall support the following environments.

### A. Outdoor Farm

- Commercial farms.
- Family farms.
- Agricultural fields.
- Organic farms.
- Experimental fields.
- Mixed vegetable farms.

### B. Greenhouse

- Glass greenhouses.
- Plastic greenhouses.
- Climate-controlled greenhouses.
- Naturally ventilated greenhouses.
- Multi-zone greenhouses.
- Nursery greenhouses.

### C. High-Rise Apartment

- Indoor apartments.
- Balconies.
- Terraces.
- Windowsills.
- Container gardens.
- Vertical racks.
- Small hydroponic systems.

### D. Rooftop Garden

- Residential rooftops.
- Commercial rooftops.
- Institutional rooftops.
- Raised beds.
- Container gardens.
- Rooftop greenhouses.

### E. Indoor Garden

- Indoor vegetable rooms.
- Home gardens.
- LED-assisted cultivation.
- Indoor nursery systems.
- Indoor hydroponic facilities.

### F. Vertical Farm

- Growing rooms.
- Vertical racks.
- Multi-level production.
- Growing trays.
- LED lighting.
- Nutrient circulation.

### G. Hydroponics

- NFT.
- DWC.
- Drip hydroponics.
- Ebb and Flow.
- Wick systems.
- Dutch Bucket systems.

### H. Aeroponics

- Low-pressure aeroponics.
- High-pressure aeroponics.
- Root chamber management.
- Nutrient misting.

### I. Container Gardens

- Pots.
- Grow bags.
- Raised beds.
- Modular containers.
- Portable gardens.

### J. Research Facilities

- Universities.
- Research laboratories.
- Experimental farms.
- Agricultural training centers.
- School gardens.

## FR-003: Vegetable Database

The system shall maintain:

- Scientific names.
- Common names.
- Local names.
- Plant families.
- Genus.
- Species.
- Cultivars.
- Synonyms.
- Plant characteristics.
- Root characteristics.
- Leaf characteristics.
- Flower characteristics.
- Fruit characteristics.
- Seed characteristics.
- Climate requirements.
- Soil requirements.
- Water requirements.
- Nutrient requirements.
- Light requirements.
- Growing seasons.
- Harvest characteristics.
- Expected yield ranges.

## FR-004: Vegetable Identification

The system shall identify vegetables through:

- Leaf photographs.
- Flower photographs.
- Fruit photographs.
- Seed photographs.
- Root photographs.
- Whole-plant photographs.

Outputs:

- Predicted species.
- Possible cultivar.
- Confidence score.
- Similar species.
- Identification explanation.
- Additional image requirements.

## FR-005: Cultivation Guide

The system shall provide scientific instructions for:

1. Variety selection.
2. Seed selection.
3. Seed preparation.
4. Germination.
5. Nursery management.
6. Transplanting.
7. Vegetative growth.
8. Flowering.
9. Fruiting.
10. Maturity.
11. Harvesting.
12. Post-harvest management.

Each stage shall include temperature, light, moisture, water, nutrient and management requirements.

## FR-006: Farm Management

- Multiple farm registration.
- Field registration.
- Field dimensions.
- Field boundary records.
- Land area calculations.
- Soil records.
- Crop assignments.
- Crop rotation.
- Field history.
- Field visualization.

## FR-007: Greenhouse Management

- Greenhouse registration.
- Greenhouse zones.
- Growing bed management.
- Temperature monitoring.
- Humidity monitoring.
- CO2 monitoring.
- Light monitoring.
- Soil moisture monitoring.
- Ventilation.
- Irrigation.
- Production records.

## FR-008: Apartment and Balcony Management

- Building registration.
- Apartment registration.
- Balcony registration.
- Terrace registration.
- Window registration.
- Available growing area.
- Container registration.
- Container dimensions.
- Growing media.
- Sunlight exposure.
- Plant spacing.
- Vertical racks.
- Vegetable recommendations.
- Watering schedules.
- Plant development monitoring.

## FR-009: Rooftop Management

- Rooftop area registration.
- Garden zone management.
- Raised beds.
- Containers.
- Drainage.
- Wind exposure.
- Sunlight exposure.
- Water storage.
- Growing media.
- Structural load awareness.

The system shall not certify structural safety. Professional verification shall be required for structural capacity.

## FR-010: Indoor Garden Management

- Indoor growing areas.
- Growing racks.
- LED lighting.
- Lighting schedules.
- Temperature.
- Humidity.
- Air circulation.
- Watering.
- Electricity consumption.

## FR-011: Vertical Farm Management

- Growing room registration.
- Rack registration.
- Rack levels.
- Growing trays.
- Plant density.
- Lighting.
- Irrigation.
- Nutrient delivery.
- Production by level.
- Yield per floor area.

## FR-012: Hydroponic Management

- Hydroponic system registration.
- Nutrient reservoirs.
- pH monitoring.
- EC monitoring.
- Water temperature.
- Nutrient formulations.
- Water circulation.
- Channel management.
- Nutrient replacement.
- Root health.

## FR-013: Aeroponic Management

- Aeroponic chambers.
- Root-zone monitoring.
- Misting schedules.
- Pumps.
- Nozzles.
- Nutrient solutions.
- Pressure records.
- System interruption alerts.
- Backup power monitoring.

## FR-014: Container Management

- Container dimensions.
- Container volume.
- Growing media.
- Drainage.
- Water retention.
- Plant density.
- Crop suitability.
- Fertilizer applications.

## FR-015: Crop Planning

- Seasonal planning.
- Annual planning.
- Crop rotation.
- Companion planting.
- Intercropping.
- Succession planting.
- Planting calendars.
- Seed quantity.
- Plant spacing.
- Expected production.

## FR-016: Nursery Management

- Seed inventory.
- Seed lot registration.
- Germination records.
- Germination percentage.
- Seedling development.
- Nursery temperature.
- Nursery humidity.
- Transplanting schedules.
- Seedling quality.

## FR-017: Crop Growth Monitoring

Record:

- Plant height.
- Leaf count.
- Stem diameter.
- Flower count.
- Fruit count.
- Fruit dimensions.
- Plant health.
- Growth photographs.
- Environmental conditions.

Stages:

- Germination.
- Seedling.
- Vegetative.
- Flowering.
- Fruiting.
- Maturity.
- Harvest.

## FR-018: Crop Growth Simulation

Inputs:

- Vegetable species.
- Cultivar.
- Planting date.
- Environment.
- Temperature.
- Humidity.
- Light.
- Water.
- Nutrients.
- Growing media.

Outputs:

- Estimated growth stages.
- Development duration.
- Environmental limitations.
- Harvest period.
- Water consumption.
- Expected yield range.

## FR-019: Soil and Growing Media Management

- Soil classification.
- Soil texture.
- Soil pH.
- Soil EC.
- Soil moisture.
- Organic matter.
- Nutrient levels.
- Substrate classification.
- Water retention.
- Drainage.
- Growing media history.

## FR-020: Fertilizer Management

- Organic fertilizers.
- Mineral fertilizers.
- NPK composition.
- Micronutrients.
- Fertilizer inventory.
- Nutrient calculations.
- Application quantities.
- Application schedules.
- Fertilizer usage history.

## FR-021: Irrigation Management

- Crop water requirements.
- Irrigation schedules.
- Drip irrigation.
- Sprinkler irrigation.
- Manual watering.
- Hydroponic water delivery.
- Water consumption.
- Soil moisture.
- Irrigation efficiency.
- Water-use calculations.

## FR-022: AI Disease Diagnosis

The system shall support:

- Leaf disease recognition.
- Fruit disease recognition.
- Stem disease recognition.
- Visible pest identification.
- Nutrient deficiency screening.
- Symptom classification.
- Confidence scoring.
- Diagnostic history.
- Diagnostic guidance.

AI inference shall operate locally.

## FR-023: Pest Management

- Pest database.
- Pest identification.
- Pest photographs.
- Pest life cycles.
- Host vegetables.
- Damage symptoms.
- Integrated pest management.
- Monitoring records.
- Treatment history.

## FR-024: Environmental Monitoring

Monitor:

- Temperature.
- Relative humidity.
- Light intensity.
- Daily Light Integral.
- CO2.
- Soil moisture.
- Water temperature.
- pH.
- EC.
- Air circulation.
- Water level.

## FR-025: Sensor Integration

Supported interfaces:

- Bluetooth LE.
- USB OTG.
- USB Serial.
- RS485 adapters.
- Local Wi-Fi/LAN.

Supported sensors:

- Temperature.
- Humidity.
- Soil moisture.
- Light.
- CO2.
- pH.
- EC.
- Water flow.
- Water level.
- Pressure.

The system shall maintain calibration records and sensor diagnostics.

## FR-026: Agricultural Automation

Optional control:

- Irrigation pumps.
- Nutrient dosing pumps.
- Ventilation fans.
- Greenhouse windows.
- LED lights.
- Water circulation pumps.
- Environmental control equipment.

Requirements:

- Manual override.
- Configurable thresholds.
- Safety interlocks.
- Equipment status.
- Event logs.
- Failure alerts.
- Local operation.

Critical equipment safety controls shall operate independently of the Android application.

## FR-027: Harvest Management

- Harvest date.
- Harvest quantity.
- Harvest quality.
- Product grade.
- Rejected quantity.
- Storage.
- Post-harvest loss.
- Yield per plant.
- Yield per growing area.
- Yield per field.

## FR-028: Yield Prediction

Estimate production using:

- Cultivar.
- Plant density.
- Cultivation area.
- Crop development.
- Environmental records.
- Historical harvests.
- Plant health.
- Cultivation method.

## FR-029: Agricultural Economics

Manage:

- Seed costs.
- Fertilizer costs.
- Labor costs.
- Water costs.
- Electricity costs.
- Equipment costs.
- Growing media costs.
- Packaging costs.
- Transportation costs.
- Production revenue.
- Gross profit.
- Net profit.
- Production cost per kilogram.

## FR-030: Agricultural Education

- Cultivation tutorials.
- Illustrated guides.
- Plant biology.
- Soil science.
- Fertilizer education.
- Irrigation education.
- Hydroponic education.
- Pest management.
- Practical exercises.
- Learning assessments.

## FR-031: Virtual Farming Simulation

- Virtual farm creation.
- Environment selection.
- Vegetable selection.
- Planting.
- Irrigation.
- Fertilization.
- Crop growth.
- Pest management.
- Harvesting.
- Economic analysis.
- Performance scoring.

## FR-032: Reporting

Generate:

- Farm reports.
- Greenhouse reports.
- Apartment garden reports.
- Rooftop reports.
- Indoor garden reports.
- Vertical farm reports.
- Hydroponic reports.
- Aeroponic reports.
- Soil reports.
- Growth reports.
- Disease reports.
- Harvest reports.
- Economic reports.
- Research reports.

Export:

- PDF.
- CSV.
- XLSX.

## FR-033: QR Code Management

Generate and scan QR codes for:

- Vegetable varieties.
- Containers.
- Growing beds.
- Fields.
- Planting batches.
- Individual plants.
- Harvest batches.
- Equipment.

All QR information shall resolve against local records.

## FR-034: Backup and Recovery

- Manual backup.
- Scheduled local backup.
- Database export.
- Database restoration.
- AI model backup.
- Integrity verification.
- Backup history.
- Removable storage.

## FR-035: User and Permission Management

- Local registration.
- Authentication.
- Role-based permissions.
- Administrator access.
- Farm owner access.
- Operator access.
- Researcher access.
- Read-only access.

## FR-036: Application Settings

- Language.
- Measurement units.
- Temperature units.
- Area units.
- Water units.
- Currency.
- Regional cultivation settings.
- AI model configuration.
- Sensor configuration.
- Database management.
- Security.
- Backup settings.

---

# 6. UNIVERSAL AGRICULTURAL INTELLIGENCE

## 6.1 Vegetable Suitability Engine

Evaluate vegetable suitability using:

- Growing environment.
- Species and cultivar.
- Available space.
- Container volume.
- Soil or growing media.
- Temperature.
- Humidity.
- Light.
- Water availability.
- Nutrient availability.
- Growing duration.
- Expected production.

Outputs:

- Suitable vegetables.
- Unsuitable conditions.
- Environmental warnings.
- Improvement recommendations.
- Estimated growing duration.
- Expected harvest period.
- Estimated production.

## 6.2 Space Optimization Engine

Calculate:

- Plant spacing.
- Row spacing.
- Maximum suitable plant quantity.
- Container capacity.
- Vertical growing capacity.
- Growing area utilization.
- Maintenance access space.

## 6.3 Environmental Suitability Engine

Compare measured environmental conditions with crop requirements.

Outputs:

- Suitable conditions.
- Unsuitable conditions.
- Environmental warnings.
- Improvement suggestions.
- Historical environmental analysis.

## 6.4 Cross-Environment Comparison

Compare identical vegetable varieties in:

- Outdoor farms.
- Greenhouses.
- Apartments.
- Rooftops.
- Indoor gardens.
- Vertical farms.
- Hydroponic systems.

Metrics:

- Yield per plant.
- Yield per growing area.
- Yield per floor area.
- Water consumption.
- Electricity consumption.
- Fertilizer consumption.
- Growing duration.
- Production costs.
- Profitability.

---

# 7. AI REQUIREMENTS

## 7.1 AI Models

1. Vegetable species identification.
2. Cultivar classification.
3. Plant disease classification.
4. Pest recognition.
5. Nutrient deficiency screening.
6. Plant growth estimation.
7. Harvest maturity assessment.
8. Yield prediction.
9. Environmental risk analysis.
10. Cultivation recommendations.

## 7.2 Local AI Architecture

- Local model storage.
- Local CPU inference.
- Model metadata.
- Model version management.
- Model compatibility validation.
- Model performance measurement.
- Manual model import.
- No cloud inference dependency.

## 7.3 AI Training

The system shall support optional local model training workflows:

- Image dataset management.
- Image annotation.
- Training dataset preparation.
- Dataset splitting.
- Model training.
- Model evaluation.
- Model versioning.
- Model export.
- On-device deployment.

AI training is optional and shall not be required for normal application operation.

---

# 8. DATABASE REQUIREMENTS

The system shall use SQLite as the primary database.

## 8.1 Organization and Environment Tables

1. organizations
2. facilities
3. buildings
4. apartments
5. cultivation_sites
6. cultivation_environments
7. growing_zones
8. growing_units
9. fields
10. greenhouses
11. rooftops
12. balconies
13. containers
14. growing_beds
15. vertical_racks
16. rack_levels
17. growing_trays

## 8.2 Vegetable Knowledge Tables

18. vegetable_families
19. vegetable_species
20. vegetable_varieties
21. plant_characteristics
22. cultivation_guides
23. cultivation_stages
24. plant_requirements

## 8.3 Production Tables

25. planting_batches
26. individual_plants
27. crop_plans
28. nursery_records
29. seed_inventory
30. growth_observations
31. crop_photos
32. soil_tests
33. growing_media
34. fertilizer_products
35. fertilizer_applications
36. irrigation_records

## 8.4 Hydroponics and Hardware Tables

37. hydroponic_systems
38. nutrient_reservoirs
39. nutrient_formulations
40. aeroponic_systems
41. equipment
42. sensor_devices
43. sensor_readings
44. automation_rules
45. equipment_events

## 8.5 Plant Health Tables

46. diseases
47. pests
48. nutrient_deficiencies
49. diagnosis_records
50. pest_management_records

## 8.6 Production and Business Tables

51. harvest_records
52. yield_predictions
53. inventory
54. expenses
55. sales
56. production_batches
57. financial_records

## 8.7 Intelligence and Administration Tables

58. ai_models
59. ai_model_versions
60. ai_inference_records
61. learning_materials
62. simulation_sessions
63. research_experiments
64. experiment_observations
65. qr_records
66. users
67. roles
68. permissions
69. application_settings
70. backup_history

## 8.8 Database Rules

- Primary keys.
- Foreign keys.
- Indexes.
- Transaction management.
- Data validation.
- Timestamps.
- Versioned migrations.
- Integrity checks.
- Full-text search.
- Consistent measurement units.
- Soft deletion where appropriate.
- Database backup and recovery.

---

# 9. USER INTERFACE REQUIREMENTS

## 9.1 Main Navigation

1. Dashboard.
2. Locations.
3. Vegetables.
4. Cultivation.
5. Planning.
6. AI Diagnosis.
7. Sensors.
8. Simulation.
9. Harvest.
10. Economics.
11. Reports.
12. Settings.

## 9.2 Environment Selector

The initial interface shall provide:

- Outdoor Farm.
- Greenhouse.
- Apartment and Balcony.
- Rooftop Garden.
- Indoor Garden.
- Vertical Farm.
- Hydroponics.
- Aeroponics.
- Container Garden.
- Research Facility.

Users shall be able to manage multiple environments within one installation.

## 9.3 Design Requirements

- Modern Material Design.
- XML-based responsive layouts.
- Light and dark themes.
- Agricultural dashboard.
- Interactive charts.
- Plant photographs.
- Growth timelines.
- 2D and optional 3D layouts.
- Clear environmental warnings.
- Accessible navigation.

---

# 10. NON-FUNCTIONAL REQUIREMENTS

## 10.1 Offline Operation

All essential functionality shall work without internet access.

The application shall not require:

- Cloud database.
- Cloud AI.
- Remote API.
- Cloud authentication.
- Online licensing.
- Remote application server.

## 10.2 Performance

Initial targets on supported Android devices:

- Startup: under 5 seconds.
- Dashboard: under 3 seconds.
- Ordinary database queries: under 1 second.
- Search: under 1 second for normal datasets.
- AI inference: target under 10 seconds.

## 10.3 Security

- Local authentication.
- Optional database encryption.
- Secure file storage.
- Protected backup files.
- Permission controls.
- Secure key management.
- Audit logging.

## 10.4 Reliability

- Transactional data updates.
- Database integrity checking.
- Safe migrations.
- Backup recovery.
- Error handling.
- Crash recovery.

## 10.5 Maintainability

- Java source code.
- XML layouts.
- Modular architecture.
- Documented interfaces.
- Unit tests.
- Integration tests.
- Version-controlled source code.

---

# 11. PROJECT DIRECTORY STRUCTURE

Recommended Android project organization:

VGI/
|
|-- app/
|   |-- src/main/
|       |-- java/com/vgi/
|       |   |
|       |   |-- MainActivity.java
|       |   |
|       |   |-- core/
|       |   |   |-- database/
|       |   |   |-- security/
|       |   |   |-- navigation/
|       |   |   |-- utilities/
|       |   |
|       |   |-- data/
|       |   |   |-- entities/
|       |   |   |-- dao/
|       |   |   |-- repository/
|       |   |
|       |   |-- domain/
|       |   |   |-- models/
|       |   |   |-- usecases/
|       |   |
|       |   |-- feature/
|       |   |   |-- dashboard/
|       |   |   |-- vegetables/
|       |   |   |-- farms/
|       |   |   |-- greenhouses/
|       |   |   |-- apartments/
|       |   |   |-- rooftops/
|       |   |   |-- indoor/
|       |   |   |-- verticalfarm/
|       |   |   |-- hydroponics/
|       |   |   |-- aeroponics/
|       |   |   |-- cultivation/
|       |   |   |-- nursery/
|       |   |   |-- growth/
|       |   |   |-- soil/
|       |   |   |-- fertilizer/
|       |   |   |-- irrigation/
|       |   |   |-- diagnosis/
|       |   |   |-- pests/
|       |   |   |-- sensors/
|       |   |   |-- harvest/
|       |   |   |-- economics/
|       |   |   |-- simulation/
|       |   |   |-- reports/
|       |   |   |-- settings/
|       |   |
|       |   |-- ai/
|       |   |   |-- inference/
|       |   |   |-- preprocessing/
|       |   |   |-- models/
|       |   |
|       |   |-- hardware/
|       |       |-- bluetooth/
|       |       |-- usb/
|       |       |-- rs485/
|       |
|       |-- res/
|       |   |-- layout/
|       |   |-- drawable/
|       |   |-- mipmap/
|       |   |-- values/
|       |   |-- menu/
|       |   |-- xml/
|       |
|       |-- assets/
|           |-- ai_models/
|           |-- vegetable_data/
|           |-- educational_materials/
|
|-- docs/
|   |-- SRS.md
|   |-- ARCHITECTURE.md
|   |-- DATABASE.md
|   |-- AI_MODELS.md
|   |-- API_DESIGN.md
|   |-- TEST_PLAN.md
|   |-- USER_MANUAL.md
|
|-- README.md
|-- build.gradle
|-- settings.gradle

All Android application source files shall use the .java extension.

All UI layouts shall use XML.

Gradle scripts shall use Groovy syntax.

---

# 12. TESTING REQUIREMENTS

## 12.1 Functional Testing

Test every functional requirement.

## 12.2 Environment Testing

Test:

- Outdoor farms.
- Greenhouses.
- Apartments.
- Balconies.
- Rooftops.
- Indoor gardens.
- Vertical farms.
- Hydroponics.
- Aeroponics.
- Container gardens.
- Research facilities.

## 12.3 Scientific Calculation Testing

Validate:

- Plant spacing.
- Plant density.
- Growing area.
- Container volume.
- Water requirements.
- Nutrient requirements.
- Fertilizer calculations.
- Yield calculations.
- Economic calculations.

## 12.4 AI Testing

Measure:

- Accuracy.
- Precision.
- Recall.
- F1 score.
- False-positive rate.
- False-negative rate.
- Confidence calibration.
- Inference time.

## 12.5 Hardware Testing

Test:

- Bluetooth communication.
- USB serial.
- RS485 adapters.
- Sensor calibration.
- Communication interruption.
- Automation safety.
- Equipment failure recovery.

## 12.6 Offline Testing

Verify:

- No internet requirement.
- Local database access.
- Local AI inference.
- Camera identification.
- Local reports.
- Local sensor connections.
- Local backup.
- Local restoration.
- Manual model import.

---

# 13. DEVELOPMENT ROADMAP

## PHASE 1: FOUNDATION

- Java Android project.
- XML UI.
- Database.
- Navigation.
- Dashboard.
- User management.
- Offline architecture.

## PHASE 2: UNIVERSAL ENVIRONMENTS

- Farm management.
- Greenhouse management.
- Apartment management.
- Balcony management.
- Rooftop management.
- Indoor garden management.
- Vertical farm management.
- Hydroponics.
- Aeroponics.
- Container gardens.

## PHASE 3: VEGETABLE KNOWLEDGE

- Vegetable database.
- Species.
- Cultivars.
- Cultivation guides.
- Identification.

## PHASE 4: CULTIVATION MANAGEMENT

- Crop planning.
- Nursery management.
- Growth monitoring.
- Soil management.
- Growing media.
- Fertilizer.
- Irrigation.

## PHASE 5: AGRICULTURAL INTELLIGENCE

- Crop-growth simulation.
- Environmental suitability.
- Space optimization.
- Yield prediction.
- AI disease diagnosis.
- Pest identification.

## PHASE 6: HARDWARE

- Bluetooth sensors.
- USB serial.
- RS485.
- Greenhouse monitoring.
- Irrigation control.
- Environmental automation.

## PHASE 7: PRODUCTION MANAGEMENT

- Harvest.
- Inventory.
- Yield analysis.
- Production costs.
- Financial management.
- Reports.

## PHASE 8: EDUCATION

- Agricultural lessons.
- Virtual farming.
- Scientific experiments.
- Training assessments.

## PHASE 9: FINAL RELEASE

- Security testing.
- Performance testing.
- Offline testing.
- Database validation.
- APK generation.
- User documentation.

---

# 14. ACCEPTANCE CRITERIA

The system shall be accepted when:

1. The Android APK installs successfully.
2. All Android application code is Java.
3. No Kotlin source files are used.
4. All UI layouts use XML.
5. The application operates without mandatory internet access.
6. SQLite operates correctly.
7. Multiple cultivation environments are supported.
8. Farms and greenhouses can be managed.
9. Apartments, balconies and rooftops can be managed.
10. Indoor and vertical farms can be managed.
11. Hydroponic and aeroponic systems can be managed.
12. Vegetable species and varieties can be managed.
13. Cultivation guides are available.
14. Planting plans can be created.
15. Soil and growing media can be managed.
16. Fertilizer and irrigation calculations work.
17. Crop development can be monitored.
18. Local AI diagnosis works for supported classes.
19. Sensor integration works with supported hardware.
20. Harvest management works.
21. Production economics can be calculated.
22. Reports can be generated.
23. Local backup and restoration work.
24. The application passes defined functional, integration, security and offline tests.

---

# 15. FUTURE EXPANSION

Possible future modules:

- Advanced 3D farm visualization.
- AI cultivar selection.
- Advanced plant phenotyping.
- Agricultural robotics.
- Automated harvesting.
- Fruit counting using computer vision.
- Local agricultural knowledge assistant.
- Desktop agricultural management.
- Local LAN synchronization.
- Advanced research analytics.
- Additional crop categories.

All future extensions shall preserve the offline-first architecture.

---

# 16. FINAL PROJECT REQUIREMENT

VGI shall be developed as a universal, modular, scientifically informed and fully offline agricultural intelligence platform.

It shall manage vegetable cultivation in traditional farms, commercial greenhouses, high-rise apartments, balconies, rooftops, indoor gardens, vertical farms, hydroponic systems, aeroponic systems, container gardens and research facilities.

The platform shall combine:

- Scientific agricultural knowledge.
- Vegetable identification.
- AI disease and pest diagnosis.
- Crop-growth simulation.
- Environmental monitoring.
- Soil and nutrient management.
- Irrigation management.
- Hardware integration.
- Production planning.
- Harvest management.
- Yield prediction.
- Agricultural economics.
- Educational simulation.

**MANDATORY DEVELOPMENT POLICY:**

- Java only.
- XML layouts only.
- Kotlin prohibited.
- SQLite local database.
- Local CPU-based AI.
- No mandatory internet.
- Android APK deployment.

The application shall provide one unified platform capable of managing multiple cultivation environments simultaneously.

**PROJECT NAME: VGI – UNIVERSAL VEGETABLE GROWING INTELLIGENCE**

**END OF MASTER SOFTWARE REQUIREMENTS SPECIFICATION**

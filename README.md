# HTTP Request Parameter Bundle Manager

![Build](https://github.com/nickdebaise/http-request-options-picker/workflows/Build/badge.svg)

An IntelliJ IDEA plugin that enables developers to define, save, and share parameter bundles for HTTP request files (.http). This plugin makes it easy to test APIs with different sets of parameters without manually editing request files.

<!-- Plugin description -->
HTTP Request Parameter Bundle Manager allows you to define parameter bundles for .http files using the `<<VAR>>` syntax. Create and manage multiple parameter sets (bundles) per environment, select them via inlay hints, and share them with your team through Git. Perfect for API testing with multiple data sets, testing different user scenarios, and debugging with specific parameter combinations.

**Key Features:**
- Define variables in .http files using `<<VAR>>` syntax (distinct from HTTP Client's `{{VAR}}`)
- Create and save parameter bundles organized by environment
- Inlay hints above HTTP requests for easy bundle visibility
- Bundles stored in `.http-params.json` for easy Git sharing
- Support for multiple environments (dev, prod, etc.)
- Validation warnings for missing variables
- Thread-safe bundle storage and management

<!-- Plugin description end -->

## Features

### Variable Syntax

Use the `<<VARIABLE_NAME>>` syntax in your .http files to define plugin-managed variables:

```http
GET https://{{server}}/api/policy/<<ID>>/project/<<PROJECT_ID>>

###

POST https://{{server}}/users/<<USER_ID>>
Content-Type: application/json

{
  "name": "Test User"
}
```

- `{{VAR}}` - HTTP Client environment variables (standard IntelliJ feature)
- `<<VAR>>` - Plugin-managed parameter bundle variables (new syntax)

### Parameter Bundles

Create parameter bundles that contain sets of variable values:

1. **Right-click in an .http file** → Select "Create HTTP Parameter Bundle"
2. **Fill in the dialog:**
   - Select environment (dev, prod, etc.)
   - Enter bundle name
   - Add description (optional)
   - Define parameter key-value pairs (automatically pre-filled with detected variables)
3. **Save** - The bundle is saved to `.http-params.json` in your project root

### Bundle Storage

Bundles are stored in `.http-params.json` at your project root:

```json
{
  "bundles": [
    {
      "environment": "dev",
      "name": "User Test 1",
      "description": "Testing user endpoints with known dev IDs",
      "params": {
        "ID": "123",
        "PROJECT_ID": "456"
      }
    },
    {
      "environment": "prod",
      "name": "Production Bug Investigation",
      "description": "IDs related to bug #1234",
      "params": {
        "ID": "abc-def-ghi",
        "PROJECT_ID": "prod-789"
      }
    }
  ]
}
```

This file can be committed to Git to share bundles with your team.

### Environment Integration

The plugin reads environments from your existing `http-client.env.json` file. If this file doesn't exist, it defaults to `dev` and `prod` environments.

### Inlay Hints

Inlay hints appear above HTTP requests that contain `<<VAR>>` variables, showing:
- Currently selected bundle (if any)
- Bundle validation status
- Link to create new bundles
- Compatible bundles for the request's variables

## Installation

### From Built Distribution

1. Build the plugin:
   ```bash
   ./gradlew buildPlugin
   ```

2. Install in IntelliJ IDEA:
   - Go to **Settings/Preferences** → **Plugins**
   - Click the gear icon ⚙️ → **Install Plugin from Disk...**
   - Select `build/distributions/http-request-options-picker-0.0.1.zip`
   - Restart the IDE

### For Development

```bash
./gradlew runIde
```

This will launch a new IntelliJ IDEA instance with the plugin installed.

## Usage Example

1. Create a file `api-tests.http`:
   ```http
   GET https://api.example.com/users/<<USER_ID>>

   ###

   POST https://api.example.com/projects/<<PROJECT_ID>>/tasks
   Content-Type: application/json

   {
     "title": "New Task",
     "assignee": "<<USER_ID>>"
   }
   ```

2. Right-click in the editor → **Create HTTP Parameter Bundle**

3. Create a bundle:
   - Environment: `dev`
   - Name: `Test User 1`
   - Parameters:
     - `USER_ID`: `user-123`
     - `PROJECT_ID`: `proj-456`

4. The bundle is now saved and can be selected via the inlay hint above each request

5. Commit `.http-params.json` to Git to share with your team

## Project Structure

```
src/main/kotlin/com/github/nickdebaise/httprequestoptionspicker/
├── model/
│   └── ParameterBundle.kt              # Data model for bundles
├── storage/
│   └── BundleStorageManager.kt          # JSON file I/O
├── service/
│   ├── VariableDetectionService.kt      # Detect <<VAR>> in files
│   ├── BundleValidationService.kt       # Validate bundles
│   └── EnvironmentService.kt            # Read http-client.env.json
├── integration/
│   ├── BundleStateManager.kt            # Track selected bundles
│   ├── BundleVariableResolver.kt        # Substitute variables
│   └── HttpRequestExecutionInterceptor.kt # Hook into execution
├── ui/
│   ├── BundleInlayHintsProvider.kt      # Inlay hints above requests
│   ├── dialog/
│   │   └── BundleEditorDialog.kt        # Create/edit dialog
│   ├── components/
│   │   └── ParameterTableModel.kt       # Parameter table
│   └── actions/
│       └── CreateBundleAction.kt        # Action to open dialog
├── listeners/
│   └── FileChangeListener.kt            # Watch JSON files
└── util/
    └── HttpRequestUtil.kt               # HTTP request detection
```

## Implementation Status

### ✅ Completed

- **Phase 1: Foundation**
  - ✅ Data model (ParameterBundle)
  - ✅ Storage manager (JSON I/O)
  - ✅ Environment service
  - ✅ File change listener

- **Phase 2: Core Services**
  - ✅ Variable detection service
  - ✅ Bundle validation service
  - ✅ Bundle state manager

- **Phase 3: UI Components**
  - ✅ Parameter table model
  - ✅ Bundle editor dialog
  - ✅ Create bundle action
  - ✅ Inlay hints provider (basic text display)

- **Phase 4: Integration**
  - ✅ Variable resolver
  - ✅ Request execution interceptor

### 🚧 Future Enhancements

- Interactive bundle selection dropdown in inlay hints
- Automatic variable substitution during HTTP execution
- Bundle import/export functionality
- Bundle templates
- Variable value suggestions from API responses
- Usage analytics

## Building

```bash
# Build the plugin
./gradlew buildPlugin

# Run tests
./gradlew test

# Run IDE with plugin
./gradlew runIde

# Verify plugin
./gradlew verifyPlugin
```

The built plugin ZIP will be in `build/distributions/`.

## Configuration

### Gradle Properties

- `platformVersion`: IntelliJ Platform version (2025.2.5)
- `pluginVersion`: Plugin version (0.0.1)
- `pluginSinceBuild`: Minimum build number (252)

### Dependencies

- **Bundled Plugin**: `com.jetbrains.restClient` (HTTP Client)
- **External**: Gson 2.10.1 (JSON serialization)

## Development Notes

- The plugin uses the declarative inlay hints API
- Bundle storage uses read-write locks for thread safety
- PSI caching is used for variable detection performance
- Bundle state persists across IDE restarts using `PersistentStateComponent`

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Run tests: `./gradlew test`
5. Submit a pull request

## License

This project is licensed under the MIT License - see the LICENSE file for details.

## Credits

Plugin based on the [IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template).

---

**Author**: nickdebaise
**Version**: 0.0.1

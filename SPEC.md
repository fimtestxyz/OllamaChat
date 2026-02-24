# Feature Specification: URL-to-Markdown Converter for OllamaChat Android

**Document Version:** 1.0  
**Date:** February 25, 2026  
**Status:** Draft  
**Author:** Product Team  
**Related Project:** [mmdclx/url-to-markdown-cli-tool](https://github.com/mmdclx/url-to-markdown-cli-tool)

---

## 1. Executive Summary

This specification outlines the requirements for integrating a **URL-to-Markdown conversion feature** into the existing **OllamaChat Android application**. This feature will allow users to convert any webpage into clean, LLM-friendly Markdown directly within the chat interface, enabling seamless feeding of web content into local LLM conversations without manual copy-pasting or external tools.

The implementation will replicate the core functionality of the `url-to-markdown-cli-tool` while adapting it for mobile Android constraints and user experience patterns.

---

## 2. Problem Statement

### Current Pain Points
- Users must manually copy-paste webpage content into OllamaChat, losing formatting and including unwanted navigation/ads
- External CLI tools require technical knowledge and cannot be used seamlessly within the chat workflow
- Dynamic JavaScript-heavy websites (SPAs) fail to render properly with simple HTTP requests
- No mobile-native solution exists for converting URLs to LLM-optimized Markdown

### User Needs
- One-tap conversion of any URL shared from browser to OllamaChat
- Clean, readable Markdown output optimized for LLM consumption
- Support for dynamic websites that load content via JavaScript
- Customizable extraction rules (include/exclude tags, remove images/links)
- Fast processing with clear feedback on mobile devices

---

## 3. Feature Overview

### 3.1 Core Functionality
Convert any webpage URL into clean Markdown format using browser automation and intelligent content extraction, then insert the result directly into the chat input or as a new message.

### 3.2 Key Capabilities (Mapped from CLI Tool)

| CLI Feature | Android Implementation | Priority |
|-------------|----------------------|----------|
| Puppeteer (headless Chrome) | Hidden WebView with JS enabled | **P0** |
| Cheerio (DOM manipulation) | Jsoup library | **P0** |
| Turndown (HTML→Markdown) | Flexmark-java (HtmlToMarkdown) | **P0** |
| `--include-tags` | UI selector for common tags (article, main, section) + custom input | **P0** |
| `--remove-tags` | Preset removal (nav, footer, ads) + custom input | **P0** |
| `--clean-content` | Toggle switch (default: ON) | **P0** |
| `--no-images` / `--no-links` | Toggle switches | **P1** |
| `--wait` | Slider (0-10 seconds, default: 2s) | **P1** |
| `--mobile`/`--tablet`/`--desktop` | Viewport selector dropdown | **P1** |
| `--show-browser` | Debug mode toggle (hidden in production) | **P2** |
| Batch processing | Not supported in v1 (future enhancement) | **P3** |

---

## 4. User Stories

### US-1: Quick Share from Browser
> **As a** researcher reading an article on my phone  
> **I want to** share the URL directly to OllamaChat from my browser  
> **So that** I can immediately discuss the content with my local LLM without manual copying

**Acceptance Criteria:**
- App appears in Android "Share" menu when sharing a URL
- Shared URL is automatically captured and displayed in conversion screen
- User can adjust settings and tap "Convert"
- Result is inserted into chat input as a code block or quoted text

### US-2: In-App URL Conversion
> **As a** user preparing a prompt about a specific webpage  
> **I want to** paste a URL into OllamaChat and convert it inline  
> **So that** I can reference web content accurately in my conversation

**Acceptance Criteria:**
- Special command `/convert <url>` or long-press URL detection
- Opens conversion modal with default settings
- Progress indicator shows loading/conversion status
- Converted Markdown replaces the URL or appears as attachment

### US-3: Custom Content Extraction
> **As a** power user extracting specific documentation sections  
> **I want to** specify which HTML tags to include/exclude  
> **So that** I get only the relevant content without noise

**Acceptance Criteria:**
- Advanced settings panel with tag selectors
- Presets for common use cases (Article, Documentation, Blog Post)
- Custom tag input field (comma-separated)
- Preview mode to see extracted content before conversion

### US-4: Dynamic Site Support
> **As a** user trying to convert a React/Vue-based website  
> **I want** the app to wait for JavaScript content to load  
> **So that** I don't get blank pages or loading spinners in my Markdown

**Acceptance Criteria:**
- Configurable wait time (0-10 seconds)
- Auto-detection of common SPA frameworks (optional future enhancement)
- Visible browser mode for debugging difficult sites
- Error handling for timeout scenarios

---

## 5. Technical Architecture

### 5.1 Component Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                    OllamaChat Android App                   │
├─────────────────────────────────────────────────────────────┤
│  ┌──────────────┐    ┌──────────────┐    ┌──────────────┐  │
│  │   UI Layer   │    │  ViewModel   │    │  Repository  │  │
│  │  - Settings  │◄──►│  - State     │◄──►│  - Cache     │  │
│  │  - Progress  │    │  - Logic     │    │  - History   │  │
│  └──────┬───────┘    └──────┬───────┘    └──────────────┘  │
│         │                   │                               │
│         ▼                   ▼                               │
│  ┌──────────────────────────────────────────────────────┐  │
│  │           UrlToMarkdownConverter (Use Case)          │  │
│  ├──────────────────────────────────────────────────────┤  │
│  │  1. Fetch & Render (WebView Wrapper)                 │  │
│  │  2. Clean & Filter (Jsoup)                           │  │
│  │  3. Convert to MD (Flexmark)                         │  │
│  └──────────────────────────────────────────────────────┘  │
│                             │                               │
│         ┌───────────────────┼───────────────────┐          │
│         ▼                   ▼                   ▼          │
│  ┌──────────────┐    ┌──────────────┐    ┌──────────────┐  │
│  │   WebView    │    │    Jsoup     │    │  Flexmark    │  │
│  │  (Headless)  │    │  (Parser)    │    │ (Converter)  │  │
│  └──────────────┘    └──────────────┘    └──────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### 5.2 Dependencies (Gradle)

```groovy
dependencies {
    // Existing OllamaChat dependencies...
    
    // New dependencies for URL-to-Markdown
    implementation 'org.jsoup:jsoup:1.17.2'                    // DOM parsing (Cheerio equivalent)
    implementation 'com.vladsch.flexmark:flexmark-all:0.64.8'  // HTML→Markdown (Turndown equivalent)
    implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3'
    
    // WebView is part of Android SDK (no additional dependency)
}
```

### 5.3 Data Flow

1. **Input**: User provides URL via Share Intent or manual entry
2. **Render**: Hidden WebView loads URL with JavaScript enabled, waits specified duration
3. **Extract**: WebView executes JS to get `document.documentElement.outerHTML`
4. **Clean**: Jsoup parses HTML, removes unwanted tags (nav, footer, scripts, etc.)
5. **Filter**: Apply include/exclude tag rules
6. **Convert**: Flexmark transforms cleaned HTML to Markdown
7. **Output**: Markdown inserted into chat input or saved as file
8. **Cache**: Store conversion history in SharedPreferences/Room

---

## 6. User Interface Design

### 6.1 Entry Points

#### Option A: Share Intent (Primary)
- User shares URL from Chrome/Firefox → Selects "OllamaChat"
- App opens directly to conversion screen with URL pre-filled

#### Option B: In-App Command
- Type `/convert` in chat input → Opens conversion dialog
- Or: Long-press detected URL in any message → Context menu "Convert to Markdown"

#### Option C: Dedicated Screen
- New bottom nav tab or drawer item: "Web Converter"
- Manual URL input field with history of recent conversions

### 6.2 Conversion Screen Layout

```
┌─────────────────────────────────────────────┐
│  ← Convert URL                              │
├─────────────────────────────────────────────┤
│  URL:                                       │
│  ┌─────────────────────────────────────┐   │
│  │ https://example.com/article         │   │
│  └─────────────────────────────────────┘   │
│                                             │
│  ⚙️ Settings (Expandable)                  │
│  ┌─────────────────────────────────────┐   │
│  │ ☑ Clean Content (remove ads/nav)    │   │
│  │ ☐ Remove Images                     │   │
│  │ ☐ Remove Links                      │   │
│  │                                     │   │
│  │ Wait Time: [━━━●━━━━] 2.0s         │   │
│  │                                     │   │
│  │ Viewport: [Mobile ▼]               │   │
│  │                                     │   │
│  │ Include Tags:                       │   │
│  │ [article] [main] [section] [+]      │   │
│  │                                     │   │
│  │ Exclude Tags:                       │   │
│  │ [nav] [footer] [aside] [+]          │   │
│  └─────────────────────────────────────┘   │
│                                             │
│  ┌─────────────────────────────────────┐   │
│  │  Preview (Markdown)                 │   │
│  │  ───────────────────────────────    │   │
│  │  # Article Title                    │   │
│  │                                     │   │
│  │  This is the converted content...   │   │
│  │                                     │   │
│  └─────────────────────────────────────┘   │
│                                             │
│  ┌─────────────────────────────────────┐   │
│  │         🔄 Convert                  │   │
│  └─────────────────────────────────────┘   │
└─────────────────────────────────────────────┘
```

### 6.3 States & Feedback

| State | UI Indicator |
|-------|-------------|
| Loading | Full-screen progress bar with "Rendering page..." |
| Converting | Spinner with "Converting to Markdown..." |
| Success | Toast: "Conversion complete!" + Preview shown |
| Error | Red banner: "Failed to load page. Try increasing wait time." |
| Timeout | Specific error: "Page took too long. Increase wait time or check URL." |

---

## 7. Functional Requirements

### FR-1: URL Input
- **FR-1.1**: Accept URL from Android Share Intent (`ACTION_SEND`)
- **FR-1.2**: Accept manual URL input with validation
- **FR-1.3**: Auto-detect URLs in chat messages (long-press context menu)
- **FR-1.4**: Maintain history of last 10 converted URLs (SharedPreferences)

### FR-2: Content Rendering
- **FR-2.1**: Use hidden WebView with JavaScript enabled
- **FR-2.2**: Support configurable wait time (0-10 seconds, step: 0.5s)
- **FR-2.3**: Support viewport presets (Mobile: 375x667, Tablet: 768x1024, Desktop: 1920x1080)
- **FR-2.4**: Support custom viewport dimensions (advanced setting)
- **FR-2.5**: Extract fully rendered HTML via `evaluateJavascript`

### FR-3: Content Cleaning
- **FR-3.1**: Default removal of: `nav`, `footer`, `aside`, `script`, `style`, `header`, `noscript`, `canvas`
- **FR-3.2**: Toggle to enable/disable default cleaning
- **FR-3.3**: Custom tag removal (comma-separated input)
- **FR-3.4**: Custom tag inclusion (extract only specified tags)
- **FR-3.5**: Handle conflicting include/exclude rules (include takes precedence)

### FR-4: Markdown Conversion
- **FR-4.1**: Convert cleaned HTML to GitHub-flavored Markdown
- **FR-4.2**: Preserve tables with proper pipe formatting
- **FR-4.3**: Toggle to remove all images (`<img>` tags)
- **FR-4.4**: Toggle to remove all links (keep text, remove `<a>` hrefs)
- **FR-4.5**: Toggle to remove specific image types (GIF, SVG)

### FR-5: Output & Integration
- **FR-5.1**: Insert converted Markdown into chat input field
- **FR-5.2**: Option to send as immediate message
- **FR-5.3**: Option to save as `.md` file (Storage Access Framework)
- **FR-5.4**: Copy to clipboard button
- **FR-5.5**: Share converted Markdown to other apps

### FR-6: Error Handling
- **FR-6.1**: Handle network timeouts with retry option
- **FR-6.2**: Handle invalid URLs with clear error message
- **FR-6.3**: Handle JavaScript errors gracefully (fallback to static HTML)
- **FR-6.4**: Handle character encoding issues (auto-detect UTF-8, GBK, etc.)
- **FR-6.5**: Log errors for debugging (optional crash reporting)

---

## 8. Non-Functional Requirements

### NFR-1: Performance
- **NFR-1.1**: Conversion complete within 15 seconds for typical articles (3G connection)
- **NFR-1.2**: App remains responsive during conversion (async processing)
- **NFR-1.3**: WebView instance reused across conversions (singleton pattern)
- **NFR-1.4**: Memory usage < 100MB during conversion process

### NFR-2: Reliability
- **NFR-2.1**: 95% success rate on static websites
- **NFR-2.2**: 80% success rate on dynamic SPAs (with appropriate wait time)
- **NFR-2.3**: Graceful degradation if WebView fails (fallback to Jsoup-only mode)

### NFR-3: Security
- **NFR-3.1**: No external API calls (all processing local)
- **NFR-3.2**: WebView security hardened (disable file access, JavaScript bridges restricted)
- **NFR-3.3**: No URL or content logging to external servers
- **NFR-3.4**: HTTPS-only warning for non-secure URLs (user confirmation)

### NFR-4: Compatibility
- **NFR-4.1**: Android 8.0 (API 26) minimum support
- **NFR-4.2**: Test on major Chinese Android ROMs (MIUI, ColorOS, HarmonyOS)
- **NFR-4.3**: Support both light and dark mode
- **NFR-4.4**: Internationalization ready (Chinese, English initial support)

### NFR-5: Accessibility
- **NFR-5.1**: All buttons have content descriptions
- **NFR-5.2**: Progress indicators announced to screen readers
- **NFR-5.3**: Minimum touch target size 48dp

---

## 9. Implementation Phases

### Phase 1: MVP (Weeks 1-2)
- [ ] Basic WebView rendering with fixed 2s wait
- [ ] Jsoup cleaning (default tag removal only)
- [ ] Flexmark conversion (no customization)
- [ ] Share Intent integration
- [ ] Insert result into chat input
- [ ] Basic error handling

### Phase 2: Enhanced Controls (Weeks 3-4)
- [ ] Configurable wait time slider
- [ ] Viewport selector (Mobile/Tablet/Desktop)
- [ ] Toggle switches (no-images, no-links, clean-content)
- [ ] Custom include/exclude tag input
- [ ] Preview screen before insertion
- [ ] Conversion history

### Phase 3: Polish & Optimization (Weeks 5-6)
- [ ] Advanced settings (custom viewport, debug mode)
- [ ] Performance optimization (WebView pooling)
- [ ] Character encoding auto-detection
- [ ] File export functionality
- [ ] Comprehensive error messages
- [ ] Unit tests and UI tests

### Phase 4: Future Enhancements (Backlog)
- [ ] Batch URL processing
- [ ] Auto-detection of SPA frameworks
- [ ] Smart wait (wait for specific element instead of fixed time)
- [ ] Ad-blocking via request interception
- [ ] Cloud sync of conversion history
- [ ] Widget for quick conversion

---

## 10. Testing Strategy

### 10.1 Test Cases

| ID | Scenario | Expected Result |
|----|----------|-----------------|
| TC-01 | Share static blog post URL | Clean Markdown with title, content, no ads |
| TC-02 | Share React-based news site (with 3s wait) | Full article content rendered correctly |
| TC-03 | Enable `--no-images` | No image references in output |
| TC-04 | Enable `--include-tags article` | Only content within `<article>` tags |
| TC-05 | Invalid URL (typo) | Clear error message, retry option |
| TC-06 | Network timeout | Timeout error after 30s, suggestion to increase wait |
| TC-07 | Chinese language website | Correct character encoding, no garbled text |
| TC-08 | Website with complex tables | Tables converted to proper Markdown pipe format |
| TC-09 | Share Intent from WeChat browser | URL captured correctly, conversion succeeds |
| TC-10 | Rapid consecutive conversions | WebView reused, no memory leaks |

### 10.2 Test Websites (Validation Suite)

| Category | Example URLs | Purpose |
|----------|-------------|---------|
| Static Blog | Medium, Substack | Test basic article extraction |
| News Sites | BBC, Xinhua | Test ad removal, multi-column layouts |
| Documentation | MDN, GitBook | Test code block preservation, tables |
| SPAs | Twitter, Reddit | Test JavaScript rendering, wait times |
| Chinese Sites | Zhihu, WeChat Articles | Test encoding, mobile viewports |
| Edge Cases | Empty pages, PDF links, Login walls | Test error handling |

---

## 11. Risks & Mitigations

| Risk | Impact | Likelihood | Mitigation |
|------|--------|------------|------------|
| WebView performance on low-end devices | High | Medium | Implement WebView pooling, add "Lite mode" fallback |
| JavaScript-heavy sites fail to render | High | Medium | Configurable wait time, debug mode, fallback to static |
| Character encoding issues (Chinese sites) | High | Low | Auto-detect charset, test on major Chinese sites |
| Memory leaks from WebView instances | Medium | Medium | Singleton pattern, explicit cleanup in `onDestroy` |
| CORS/security restrictions on some sites | Medium | Low | Warning message, optional "disable web security" advanced toggle |
| Google Play policy on WebView automation | Low | Low | Ensure transparent user consent, no hidden background activity |

---

## 12. Success Metrics

### Quantitative
- **Adoption Rate**: 30% of active users try feature within first month
- **Success Rate**: >90% conversion success on top 100 tested URLs
- **Performance**: Average conversion time <8 seconds
- **Retention**: 50% of users who try feature use it again within a week

### Qualitative
- User feedback indicates "saves time compared to manual copy-paste"
- Positive reviews mentioning "clean Markdown output"
- Reduced support tickets about "how to share web content with LLM"

---

## 13. Open Questions

1. **Q1**: Should we implement a "smart wait" that detects when page content stabilizes vs. fixed timer?
   - *Recommendation*: Start with fixed timer (simpler), add smart wait in Phase 4

2. **Q2**: Do we need to support authentication-required sites (login walls)?
   - *Recommendation*: Out of scope for v1, document limitation clearly

3. **Q3**: Should converted Markdown be sent as user message or system attachment?
   - *Recommendation*: Insert into input field (user can edit before sending)

4. **Q4**: How to handle extremely long articles (>10k words)?
   - *Recommendation*: Add truncation option with warning, let user decide

5. **Q5**: Should we cache converted results to avoid re-processing same URL?
   - *Recommendation*: Yes, implement simple URL→Markdown cache with 24h TTL

---

## 14. Appendix

### A. Glossary
- **SPA**: Single Page Application (websites that load content dynamically via JavaScript)
- **WebView**: Android component for rendering web content within apps
- **RAG**: Retrieval-Augmented Generation (LLM architecture pattern)
- **Jsoup**: Java HTML parser library
- **Flexmark**: Java Markdown processor library

### B. References
- [url-to-markdown-cli-tool GitHub Repository](https://github.com/mmdclx/url-to-markdown-cli-tool)
- [Android WebView Documentation](https://developer.android.com/reference/android/webkit/WebView)
- [Jsoup Official Site](https://jsoup.org/)
- [Flexmark-java GitHub](https://github.com/vsch/flexmark-java)
- [Android Share Intent Guide](https://developer.android.com/training/sharing/send)

### C. Related OllamaChat Features
- Chat input enhancements
- File attachment handling
- Message formatting (Markdown rendering)
- Settings persistence

---

**End of Specification Document**

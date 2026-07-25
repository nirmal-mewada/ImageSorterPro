package com.imagesorter.controller;

import com.imagesorter.MemUtils;
import com.imagesorter.model.*;
import com.imagesorter.service.ConfigService;
import com.imagesorter.service.ImageService;
import com.imagesorter.videoplayer.FastVideoThumbnailUtil;
import com.imagesorter.videoplayer.Player;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.shape.Polygon;
import javafx.stage.DirectoryChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

import static com.imagesorter.utils.ImageUtils.humanReadableByteCountSI;
import static com.imagesorter.utils.ImageUtils.rotateExifOrientation;

/**
 * Controller for the main application window
 * Handles UI interactions, keyboard shortcuts, and image operations
 */
public class MainController implements Initializable {


    // FXML injected components
    @FXML private MenuItem openFolderMenuItem;
    @FXML private MenuItem configureFoldersMenuItem;
    @FXML private MenuItem exitMenuItem;
    @FXML private MenuItem toggleLeftViewMenuItem;
    @FXML private MenuItem toggleRightViewMenuItem;
    @FXML private MenuItem toggleThumbnailBoxMenuItem;
    @FXML private MenuItem helpShortcutsMenuItem;
//    @FXML private MenuItem resetFocus;

    @FXML private  CheckBox clickToMoveCheckBox;
    @FXML private  CheckBox autoAdvanceCheckBox;

    @FXML private ListView<String> hotkeyListView;
    @FXML private TextField shortcutSearchField;
    private final List<String> allHotkeyDisplays = new ArrayList<>();
    @FXML private VBox rightVBox;
    @FXML private GridPane metadataGridPane;
    @FXML private ImageView imageView;
    @FXML private HBox thumbnailBox;
    @FXML private HBox thumbnailContainer;
    @FXML private ToggleButton pinLeftButton;
    @FXML private ToggleButton pinRightButton;
    @FXML private ToggleButton pinThumbnailButton;
    @FXML private VBox leftVBox;
    @FXML private SplitPane horizontalSplitPane;
    @FXML private SplitPane verticalSplitPane;
    @FXML private ScrollPane imageScrollPane;

    @FXML private HBox topBar;
    @FXML private javafx.scene.control.MenuBar mainMenuBar;
    @FXML private Button undoActionButton;
    @FXML private Button slideshowActionButton;
    @FXML private javafx.scene.shape.SVGPath slideshowActionIcon;
    @FXML private Tooltip slideshowActionTooltip;
    @FXML private Button fullscreenActionButton;
    @FXML private MenuButton sortActionButton;
    @FXML private Button preferencesActionButton;
    @FXML private Button hideTopButton;
    @FXML private MenuItem toggleTopViewMenuItem;

    @FXML private Button hideLeftButton;
    @FXML private Button hideRightButton;

    private boolean topBarExplicitlyHidden = false;

    private RadioMenuItem btnSortByName;
    private RadioMenuItem btnSortByCreated;
    private RadioMenuItem btnSortByModified;
    private RadioMenuItem btnSortBySize;
    private RadioMenuItem btnSortAsc;
    private RadioMenuItem btnSortDesc;
    @FXML private VBox centerVBox;
    @FXML private ToggleButton galleryViewButton;
    @FXML private ListView<Integer> galleryListView;

    @FXML private Label currentFileLabel;
    @FXML private Label progressLabel;
    @FXML private Label remainingLabel;
    @FXML private Label currentFolderLabel;
    @FXML private Label memoryUsage;
    @FXML private Label lastAction;

    @FXML private ProgressBar progressBar;

    // Injected components for new features
    @FXML private Menu bookmarksMenu;
    @FXML private MenuItem addBookmarkMenuItem;
    @FXML private MenuItem removeBookmarkMenuItem;
    @FXML private SeparatorMenuItem bookmarksSeparator;

    @FXML private RadioMenuItem actionModeMoveMenuItem;
    @FXML private RadioMenuItem actionModeCopyMenuItem;
    @FXML private RadioMenuItem actionModeStagedMoveMenuItem;
    @FXML private RadioMenuItem actionModeStagedCopyMenuItem;

    @FXML private RadioMenuItem interval1sMenuItem;
    @FXML private RadioMenuItem interval2sMenuItem;
    @FXML private RadioMenuItem interval3sMenuItem;
    @FXML private RadioMenuItem interval5sMenuItem;
    @FXML private RadioMenuItem interval10sMenuItem;
    @FXML private RadioMenuItem intervalCustomMenuItem;

    @FXML private CheckMenuItem preloadVideosMenuItem;

    @FXML private Menu appearanceMenu;

    @FXML private RadioMenuItem themePrimerLightMenuItem;
    @FXML private RadioMenuItem themePrimerDarkMenuItem;
    @FXML private RadioMenuItem themeNordLightMenuItem;
    @FXML private RadioMenuItem themeNordDarkMenuItem;
    @FXML private RadioMenuItem themeCupertinoLightMenuItem;
    @FXML private RadioMenuItem themeCupertinoDarkMenuItem;
    @FXML private RadioMenuItem themeDraculaMenuItem;

    @FXML private MenuItem applyRulesMenuItem;

    @FXML private HBox batchControlsBox;
    @FXML private Label stagedCountLabel;
    @FXML private Button commitBatchButton;
    @FXML private Button clearBatchButton;

    // Additional state variables
    private final List<StagedAction> stagedActions = new ArrayList<>();
    private Timeline slideshowTimeline;
    private boolean isSlideshowPlaying = false;
    private int slideshowInterval = 3;
    private boolean isFullScreenListenerRegistered = false;
    private boolean wasLeftVisibleBeforeFS = true;
    private boolean wasRightVisibleBeforeFS = true;
    private boolean wasThumbnailVisibleBeforeFS = true;
    private boolean isUpdatingSortingUI = false;
    private boolean galleryViewActive = false;
    private static final int GALLERY_THUMB_SIZE = 130;
    private int galleryColumns = 5;
    private int galleryImageCount = 0;

    // Services
    private ImageService imageService;
    private ConfigService configService;

    // Current state
    private List<ImageFile> currentImages;
    private int currentImageIndex = -1;
    private File currentSourceFolder;
    private final Deque<LastAction> lastActionInfo = new LinkedList<>();
    @FXML private StackPane mediaContainer;
    private  Player currentMediaPlayer;
    private boolean keyFilterRegistered = false;
    private Task<Image> currentImageLoadTask = null;
    private java.util.concurrent.Future<?> currentImageLoadFuture = null;
    private Timeline preCacheTimeline = null;
    private String lastThumbnailStateKey = "";



    Consumer<Integer> progressUpdaterCallback = (i) -> {
//        Platform.runLater(() -> {
//            remainingLabel.setText(imageService.getCacheStats().toString());
//        });
    };

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Initialize services
        imageService = new ImageService();
        configService = ConfigService.getInstance();

        // Setup UI components
        setupImageView();
        setupHotkeyList();
        setupMenuItems();
        setupTopBarAndHideButtons();
        setupNewFeatures();
        applyLayoutVisibilityFromConfig();

        // Update UI with current config
        updateHotkeyList();

        // Set initial status
        updateStatusBar();

        openLastOpenedFolder();
        setupKeyboardFocus();

        // Listen to width changes to dynamically recalculate and redraw thumbnails
        thumbnailBox.widthProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal.doubleValue() > 0) {
                updateThumbnails();
            }
        });

        // Listen to height changes to dynamically resize thumbnails when separator is adjusted
        thumbnailBox.heightProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal.doubleValue() > 0) {
                updateThumbnails();
            }
        });

        updateThumbnails();
    }

    private void openLastOpenedFolder() {
        String lastOpenedPath = configService.getConfig().getLastOpenedFolder();
        if(lastOpenedPath != null && new File(lastOpenedPath).exists()){
            System.out.println("Loading: "+configService.getConfig().getLastOpenedFolder());
            loadImagesFromFolder(new File(lastOpenedPath));
        }
    }

    private void setupKeyboardFocus() {
        // Set up keyboard focus and event handling
        Platform.runLater(() -> {
            if (mediaContainer.getScene() != null) {
                // Make the root focusable and request focus
                mediaContainer.getScene().getRoot().setFocusTraversable(true);
                mediaContainer.getScene().getRoot().requestFocus();

                setupFullScreenListener();

                 if (!keyFilterRegistered) {
                     mediaContainer.getScene().addEventFilter(KeyEvent.KEY_PRESSED, this::handleKeyPressed);
                     
                     // Clear focus on text inputs when clicking outside them to restore hotkeys
                     mediaContainer.getScene().addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                         Node target = (Node) event.getTarget();
                         boolean isInteractive = false;
                         Node node = target;
                         while (node != null) {
                             if (node instanceof javafx.scene.control.TextInputControl || 
                                 node instanceof javafx.scene.control.Button || 
                                 node instanceof javafx.scene.control.ListCell || 
                                 node instanceof javafx.scene.control.ListView) {
                                 isInteractive = true;
                                 break;
                             }
                             node = node.getParent();
                         }
                         if (!isInteractive) {
                             setupKeyboardFocus();
                         }
                     });
                     
                     keyFilterRegistered = true;
                 }
            }
        });
    }

    private void setupImageView() {
        // Configure image view properties
        imageView.setPreserveRatio(true);
        imageView.setSmooth(configService.getConfig().isSmooth());
        imageView.setCache(false);
        imageView.setPickOnBounds(true); // Important for mouse events



        // Bind image view size to scroll pane's viewport
        imageView.fitWidthProperty().bind(imageScrollPane.widthProperty().subtract(10));
        imageView.fitHeightProperty().bind(imageScrollPane.heightProperty().subtract(10));

        // Add mouse click handlers for navigation
        imageView.setOnMouseClicked(this::handleImageClick);


        // Add scroll handler for navigation
        EventHandler<ScrollEvent> scrollEventEventHandler = event -> {
            if (event.getDeltaY() < 0) {
                navigateNext();
            } else {
                navigatePrevious();
            }
            event.consume();
        };
        imageScrollPane.setOnScroll(scrollEventEventHandler);

        thumbnailBox.setOnScroll(scrollEventEventHandler);


        // Also add click handler to the scroll pane as backup
        imageScrollPane.setOnMouseClicked(event -> {
            if (event.getTarget() == imageScrollPane ||
                    event.getTarget() == imageScrollPane.getContent()) {

                double clickX = event.getX();
                double centerX = imageScrollPane.getWidth() / 2;

                if (clickX > centerX) {
                    navigateNext();
                } else {
                    navigatePrevious();
                }
                event.consume();
            }
            setupKeyboardFocus();
        });
    }

    private void setupHotkeyList() {
        hotkeyListView.setCellFactory(listView -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                    setTooltip(null);
                } else {
                    setText(item);
                    setStyle("-fx-font-family: 'Consolas', 'Monaco', 'Courier New', monospace; " +
                            "-fx-font-size: 12px; " +
                            "-fx-padding: 5 8 5 8;");

                    // Extract the folder path for tooltip
                    if (item.contains("] ") && !item.contains("<Not Configured>")) {
                        String path = item.substring(item.indexOf("] ") + 2);
                        setTooltip(new Tooltip("Click or press hotkey to move image to:\n" + path));
                    }
                }
            }
        });
        hotkeyListView.setOnMouseClicked(mouseEvent -> {
            Object target = mouseEvent.getTarget();
            while (target instanceof Node && !(target instanceof ListCell)) {
                target = ((Node) target).getParent();
            }
            if (target instanceof ListCell) {
                String value = (String) ((ListCell<?>) target).getItem();
//                    System.out.println("Clicked text: " + value);
                if(value != null && !value.trim().equals("") && clickToMoveCheckBox.isSelected()){
                    //extract char from squire brackets at start and send ot to move files method
                    String key = value.charAt(1)+"";
                    if(key.matches("[1-9a-z]")){
                        moveToFolder(key,mouseEvent.isShiftDown());
                    }
                }
            }
        });

        if (shortcutSearchField != null) {
            shortcutSearchField.textProperty().addListener((obs, oldVal, newVal) -> filterHotkeyList());
            shortcutSearchField.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ESCAPE) {
                    shortcutSearchField.clear();
                    setupKeyboardFocus();
                }
            });
        }
    }

    private void setupMenuItems() {
        openFolderMenuItem.setOnAction(e -> openFolder());
        configureFoldersMenuItem.setOnAction(e -> openConfigDialog(0));
        applyRulesMenuItem.setOnAction(e -> applyRulesToFolder());
        exitMenuItem.setOnAction(e -> Platform.exit());
        toggleLeftViewMenuItem.setOnAction(e -> toggleNodeVisibility(leftVBox));
        toggleRightViewMenuItem.setOnAction(e -> toggleNodeVisibility(rightVBox));
        toggleThumbnailBoxMenuItem.setOnAction(e -> toggleNodeVisibility(thumbnailContainer));
        toggleTopViewMenuItem.setOnAction(e -> toggleTopBarVisibility());
        helpShortcutsMenuItem.setOnAction(e -> showShortcuts());
//        resetFocus.setOnAction(e -> setupKeyboardFocus());

        // Video player preload toggle
        preloadVideosMenuItem.setSelected(configService.getConfig().isPreloadVideos());
        preloadVideosMenuItem.setOnAction(e -> {
            boolean selected = preloadVideosMenuItem.isSelected();
            configService.getConfig().setPreloadVideos(selected);
            configService.saveConfig();
            if (!selected) {
                imageService.clearVideoPlayerCache();
            }
        });
    }

    private void showShortcuts() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Keyboard Shortcuts");
        alert.setHeaderText("Here are the available keyboard shortcuts:");

        String shortcuts =
                "MOVE:\n" +
                        "  - 1-9, a-z: Move to configured folder.\n" +
                        "  - Shift + 1-9, a-z: Move to configured folder and archive.\n" +
                        "  - 0 or Numpad 0: Move to global archive folder.\n" +
                        "\n" +
                        "NAVIGATION:\n" +
                        "  - Right Arrow: Next image.\n" +
                        "  - Left Arrow: Previous image.\n" +
                        "  - Mouse Click: Left side for previous, right side for next.\n" +
                        "  - Mouse Scroll: Up for previous, down for next.\n" +
                        "\n" +
                        "ACTIONS:\n" +
                        "  - Ctrl + Z: Undo last action.\n" +
                        "  - Delete or -: Delete current image.\n" +
                        "  - Ctrl + R: Rotate image right.\n" +
                        "  - Ctrl + L: Rotate image left.\n" +
                        "  - Ctrl + Alt + O: Open image in external viewer.\n" +
                        "\n" +
                        "CONFIGURATION:\n" +
                        "  - Ctrl + Shift + 1-9, a-z: Choose on-demand folder.\n" +
                        "  - Ctrl + O: Open folder.\n" +
                        "  - Ctrl + P: Open configuration dialog.\n" +
                        "\n" +
                        "VIEW:\n" +
                        "  - F1: Show this help dialog.\n" +

                        "  - F11 or Enter: Toggle full screen mode.\n" +
                        "  - Spacebar: Play/Pause video.\n";

        alert.setContentText(shortcuts);
        alert.showAndWait();
    }

    private void applyLayoutVisibilityFromConfig() {
        ConfigSettings config = configService.getConfig();
        if (!config.isShowLeftPane()) {
            if (horizontalSplitPane != null) {
                horizontalSplitPane.getItems().remove(leftVBox);
            }
        }
        if (!config.isShowRightPane()) {
            if (horizontalSplitPane != null) {
                horizontalSplitPane.getItems().remove(rightVBox);
            }
        }
        if (!config.isShowThumbnailBox()) {
            if (verticalSplitPane != null) {
                verticalSplitPane.getItems().remove(thumbnailContainer);
            }
        }
    }

    private void toggleNodeVisibility(Node node) {
        ConfigSettings config = configService.getConfig();
        if (node == leftVBox) {
            if (horizontalSplitPane != null) {
                if (horizontalSplitPane.getItems().contains(leftVBox)) {
                    horizontalSplitPane.getItems().remove(leftVBox);
                    config.setShowLeftPane(false);
                } else {
                    horizontalSplitPane.getItems().add(0, leftVBox);
                    horizontalSplitPane.setDividerPositions(0.2);
                    config.setShowLeftPane(true);
                }
            }
        } else if (node == rightVBox) {
            if (horizontalSplitPane != null) {
                if (horizontalSplitPane.getItems().contains(rightVBox)) {
                    horizontalSplitPane.getItems().remove(rightVBox);
                    config.setShowRightPane(false);
                } else {
                    horizontalSplitPane.getItems().add(rightVBox);
                    config.setShowRightPane(true);
                }
            }
        } else if (node == thumbnailContainer || node == thumbnailBox) {
            if (verticalSplitPane != null) {
                if (verticalSplitPane.getItems().contains(thumbnailContainer)) {
                    verticalSplitPane.getItems().remove(thumbnailContainer);
                    config.setShowThumbnailBox(false);
                } else {
                    verticalSplitPane.getItems().add(0, thumbnailContainer);
                    verticalSplitPane.setDividerPositions(0.1);
                    config.setShowThumbnailBox(true);
                }
            }
        }
        configService.saveConfig();
    }

    @FXML
    private void handleKeyPressed(KeyEvent event) {
        Scene scene = mediaContainer.getScene();
        if (scene != null) {
            Node focusOwner = scene.getFocusOwner();
            if (focusOwner instanceof javafx.scene.control.TextInputControl) {
                return; // Let the text field handle typing and keyboard shortcuts
            }
            if (focusOwner instanceof javafx.scene.control.ButtonBase && 
                (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE)) {
                return; // Let focused buttons/toggle-buttons handle Enter/Space
            }
        }

        KeyCode code = event.getCode();
        String keyText = code.getName().toLowerCase();
        boolean handled = true;

        if (code == KeyCode.ENTER) {
            toggleFullScreen();
        } else if (code == KeyCode.F5) {
            if (isSlideshowPlaying) {
                stopSlideshow();
            } else {
                startSlideshow();
            }
        } else if (event.isControlDown() && code == KeyCode.Z) {
            undoLastAction();
        } else if (event.isControlDown() && event.isShiftDown() && keyText.matches("[1-9a-z]")) {
            chooseOnDemandFolder(event, keyText);
        } else if (event.isControlDown() && event.isAltDown() && code == KeyCode.O) {
            openInExternalViewer();
        } else if (currentImages == null || currentImages.isEmpty()) {
            handled = false;
        } else if (keyText.matches("[1-9a-z]") && !event.isControlDown()) {
            moveToFolder(keyText, event.isShiftDown());
        } else {
            switch (code) {
                case RIGHT:
                    navigateNext();
                    break;
                case LEFT:
                    navigatePrevious();
                    break;
                case DELETE:
                case MINUS:
                    deleteCurrentImage();
                    break;
                case NUMPAD0:
                case DIGIT0:
                    moveToArchive(currentSourceFolder);
                    break;
                case O:
                    if (event.isControlDown())
                        openFolder();
                    else
                        handled = false;
                    break;
                case P:
                    if (event.isControlDown()) {
                        if (event.isShiftDown()) {
                            openConfigDialog(2);
                        } else {
                            openConfigDialog(0);
                        }
                    } else {
                        handled = false;
                    }
                    break;
                case SPACE:
                    if (currentMediaPlayer != null && currentMediaPlayer.player != null) {
                        javafx.scene.media.MediaPlayer.Status status = currentMediaPlayer.player.getStatus();
                        if (status == javafx.scene.media.MediaPlayer.Status.PLAYING) {
                            currentMediaPlayer.player.pause();
                        } else {
                            currentMediaPlayer.player.play();
                        }
                    } else {
                        handled = false;
                    }
                    break;
                default:
                    handled = false;
                    break;
            }
        }
        if (handled) {
            event.consume();
        }
    }

    /**
     * TODO Not verified
     * @param rotateRight
     */
    private void rotateCurrentImage(boolean  rotateRight) {
        if (currentImages != null && currentImageIndex >= 0 && currentImageIndex < currentImages.size()) {
            ImageFile currentImageFile = currentImages.get(currentImageIndex);
            File fileToRotate = currentImageFile.getFile();
            if (fileToRotate.exists()) {
                try {
                    rotateExifOrientation(fileToRotate, rotateRight);
                    imageService.clearCache(currentImageFile);
                    currentImageFile.setExifRotate(null); // reset to force re-read
                    displayCurrentImage();
                } catch (Exception e) {
                    showAlert("Error", "Could not rotate image: " + e.getMessage());
                }
            } else {
                showAlert("Error", "Image file does not exist.");
            }
        }
    }

    private void openInExternalViewer() {
        if (currentImages != null && currentImageIndex >= 0 && currentImageIndex < currentImages.size()) {
            ImageFile currentImageFile = currentImages.get(currentImageIndex);
            File fileToOpen = currentImageFile.getFile();
            if (fileToOpen.exists()) {
                try {
                    Desktop.getDesktop().open(fileToOpen);
                } catch (IOException e) {
                    showAlert("Error", "Could not open image in external viewer: " + e.getMessage());
                }
            } else {
                showAlert("Error", "Image file does not exist.");
            }
        }
    }

    private void chooseOnDemandFolder(KeyEvent event, String keyText) {
        DirectoryChooser directoryChooser = new DirectoryChooser();
        directoryChooser.setTitle("Select Folder for Hotkey " + keyText);
        Stage stage = (Stage) mediaContainer.getScene().getWindow();
        String defaultFileChooseLocation = configService.getConfig().getDefaultFileChooseLocation();
        if(defaultFileChooseLocation != null){
            directoryChooser.setInitialDirectory(new File(defaultFileChooseLocation));
        }

        File selectedDirectory = directoryChooser.showDialog(stage);
        if (selectedDirectory != null) {
            String absolutePath = selectedDirectory.getAbsolutePath();
            configService.getConfig().setFolderPath(keyText, absolutePath);
            lastAction.setText("Configuration saved: "+keyText+"->"+ absolutePath);
            configService.saveConfig();
            updateHotkeyList();
        }
    }


    private void handleImageClick(MouseEvent event) {
        if (event.getClickCount() == 1) {
            // Get the actual displayed image bounds
            double imageWidth = imageView.getFitWidth();
            if (imageWidth <= 0) {
                // Fallback to bounds if fitWidth is not set
                imageWidth = imageView.getBoundsInLocal().getWidth();
            }

            // Check which side of the image was clicked
            double clickX = event.getX();
            double centerX = imageWidth / 2;

            if (clickX > centerX) {
                navigateNext();
            } else {
                navigatePrevious();
            }
        }
        event.consume();
        setupKeyboardFocus();

    }

    private void handleVideoClick(MouseEvent event) {
        // If clicking on the bottom controls area (MediaBar), don't trigger navigation
        if (event.getY() > mediaContainer.getHeight() - 50) {
            setupKeyboardFocus();
            return;
        }

        if (event.getClickCount() == 1 && clickToMoveCheckBox.isSelected()) {
            double clickX = event.getX();
            double centerX = mediaContainer.getWidth() / 2;

            if (clickX > centerX) {
                navigateNext();
            } else {
                navigatePrevious();
            }
        }
        setupKeyboardFocus();
    }

    private void openFolder() {
        DirectoryChooser directoryChooser = new DirectoryChooser();
        directoryChooser.setTitle("Select Image Folder");

        File selectedDirectory;
        if (currentSourceFolder != null) {
            directoryChooser.setInitialDirectory(currentSourceFolder);
        }
        selectedDirectory = directoryChooser.showDialog(mediaContainer.getScene().getWindow());


        if (selectedDirectory != null && selectedDirectory.exists()) {
            currentImageIndex = 0;
            loadImagesFromFolder(selectedDirectory);
        }
    }

    private void loadImagesFromFolder(File folder) {
        currentSourceFolder = folder;

        // Show loading indicator
        progressBar.setVisible(true);
        currentFileLabel.setText("Loading images...");

        // Load images in background thread
        Task<List<ImageFile>> loadTask = new Task<>() {
            @Override
            protected List<ImageFile> call() {
                return imageService.loadImagesFromFolder(folder);
            }

            @Override
            protected void succeeded() {
                Platform.runLater(() -> {
                    currentImages = getValue();
                    if (currentImageIndex < 1) // keep current index in case of reload
                        currentImageIndex = 0;

                    if (!currentImages.isEmpty()) {
                        displayCurrentImage();
                    } else {
                        showAlert("No Images", "No supported image files found in the selected folder.");
                    }

                    progressBar.setVisible(false);
                    updateStatusBar();
                    configService.getConfig().setLastOpenedFolder(folder.getAbsolutePath());
                    currentFolderLabel.setText(folder.getAbsolutePath());
                });
            }

            @Override
            protected void failed() {
                Platform.runLater(() -> {
                    showAlert("Error", "Failed to load images from folder: " + getException().getMessage());
                    progressBar.setVisible(false);
                });
            }
        };

        new Thread(loadTask).start();
    }

    private synchronized void displayCurrentImage() throws RuntimeException {
        // Cancel any running image load task and interrupt its executing thread
        if (currentImageLoadTask != null && currentImageLoadTask.isRunning()) {
            currentImageLoadTask.cancel();
        }
        if (currentImageLoadFuture != null) {
            currentImageLoadFuture.cancel(true);
        }

        if (currentImages == null || currentImageIndex < 0 || currentImageIndex >= currentImages.size()) {
            imageView.setImage(null);
            return;
        }

        // Cancel out-of-window pre-cache tasks immediately to avoid thread starvation
        imageService.cancelOutOfWindowPreCacheTasks(
            currentImages, 
            currentImageIndex, 
            configService.getConfig().getPrevCache(), 
            configService.getConfig().getNextCache()
        );

        ImageFile currentImageFile = currentImages.get(currentImageIndex);

        // Dispose previous player immediately so native decoders are freed before creating the new player
        if (currentMediaPlayer != null) {
            currentMediaPlayer.dispose();
            currentMediaPlayer = null;
        }

        if(currentImageFile.isVideoFile()){
            System.out.println("Video file detected: "+ currentImageFile.getName());
            Player videoPlayer;
            try {
                // Try to use a pre-cached MediaPlayer for instant video loading
                javafx.scene.media.MediaPlayer cachedMp = imageService.getCachedVideoPlayer(currentImageFile);
                if (cachedMp != null) {
                    System.out.println("Video player cache hit: " + currentImageFile.getName());
                    videoPlayer = new Player(currentImageFile, cachedMp);
                } else {
                    System.out.println("Video player cache miss: " + currentImageFile.getName());
                    videoPlayer = new Player(currentImageFile);
                }
                videoPlayer.setOnMouseClicked(this::handleVideoClick);
                // Bind fit dimensions to the scroll pane — same pattern as imageView
                // (imageScrollPane.widthProperty/.heightProperty). This is the external,
                // layout-cycle-free source; the Player's own size can't be used because
                // it creates a feedback loop through the MediaView's native resolution.
                videoPlayer.bindToContainer(
                        imageScrollPane.widthProperty(),
                        imageScrollPane.heightProperty()
                );
            } catch (Exception e) {
                System.err.println("Failed to initialize video player: " + e.getMessage());
                return;
            }

            mediaContainer.getChildren().clear();
            mediaContainer.getChildren().add(videoPlayer);

            // Keep reference for stopping later
            currentMediaPlayer = videoPlayer;
            currentMediaPlayer.play();

            // Resolve EXIF rotation asynchronously if not already pre-cached
            if (currentImageFile.getExifRotate() == null) {
                final Player vp = videoPlayer;
                final ImageFile imgFile = currentImageFile;
                imageService.submitTask(() -> {
                    imageService.ensureExifRotation(imgFile);
                    if (imgFile.getExifRotate() != null && imgFile.getExifRotate() != 0) {
                        Platform.runLater(() -> {
                            // Only apply if this player is still the active one
                            if (currentMediaPlayer == vp) {
                                vp.setRotation();
                            }
                        });
                    }
                });
            }

            // Refresh metadata details once the media player loads dimensions/duration
            currentMediaPlayer.player.statusProperty().addListener((obs, oldStatus, newStatus) -> {
                if (newStatus == javafx.scene.media.MediaPlayer.Status.READY) {
                    Platform.runLater(this::updateMetadataPanel);
                }
            });

        } else {
            if (!mediaContainer.getChildren().contains(imageView)) {
                mediaContainer.getChildren().clear();
                mediaContainer.getChildren().add(imageView);
            }

            Image image = imageService.getCachedImage(currentImageFile);

            if (image != null) {
                imageView.setImage(image);
                mediaContainer.requestLayout();
                imageScrollPane.requestLayout();
            } else {
                System.out.println("cache miss" + currentImageFile.getName());
                imageView.setImage(null);
                currentImageLoadTask = imageService.createLoadImageTask(currentImageFile);
                currentImageLoadTask.setOnSucceeded(e -> {
                    Image img = currentImageLoadTask.getValue();
                    if (img != null) {
                        imageView.setImage(img);
                        updateMetadataPanel();
                        mediaContainer.requestLayout();
                        imageScrollPane.requestLayout();
                    }
                });
                currentImageLoadTask.setOnFailed(e -> {
                    Throwable ex = currentImageLoadTask.getException();
                    System.err.println("Failed to load image: " + currentImageFile.getName() + " - " + (ex != null ? ex.getMessage() : ""));
                });
                currentImageLoadFuture = imageService.submitTask(currentImageLoadTask);
            }
        }

        updateStatusBar();
        updateThumbnails();
        updateMetadataPanel();

        if (galleryViewActive) {
            int imageCount = currentImages != null ? currentImages.size() : 0;
            if (galleryImageCount != imageCount) {
                populateGallery(); // folder changed — full rebuild
            } else {
                updateGallerySelection(); // navigation only — just move the highlight
            }
        }

        // Debounce pre-caching to avoid heavy thread pool task submissions during rapid scrolling
        if (preCacheTimeline != null) {
            preCacheTimeline.stop();
        }
        preCacheTimeline = new Timeline(new KeyFrame(
            Duration.millis(150),
            ae -> imageService.preCacheImages(currentImages, currentImageIndex, 
                                              configService.getConfig().getPrevCache(), 
                                              configService.getConfig().getNextCache(), 
                                              progressUpdaterCallback)
        ));
        preCacheTimeline.play();

    }

    // ── Gallery View ────────────────────────────────────────────────────────────

    private void setupGalleryListView() {
        galleryListView.setFixedCellSize(GALLERY_THUMB_SIZE + 44);
        galleryListView.setFocusTraversable(false);
        galleryListView.setCellFactory(lv -> new ListCell<Integer>() {
            @Override
            protected void updateItem(Integer rowStart, boolean empty) {
                super.updateItem(rowStart, empty);
                if (empty || rowStart == null || currentImages == null) {
                    setGraphic(null);
                    return;
                }
                HBox row = new HBox(8);
                row.setPadding(new Insets(4, 8, 4, 8));
                for (int col = 0; col < galleryColumns; col++) {
                    int idx = rowStart + col;
                    if (idx >= currentImages.size()) break;
                    final int cellIndex = idx;
                    ImageFile imageFile = currentImages.get(idx);

                    VBox cell = new VBox(4);
                    cell.setAlignment(Pos.TOP_CENTER);
                    cell.setPrefWidth(GALLERY_THUMB_SIZE + 16);
                    cell.setMaxWidth(GALLERY_THUMB_SIZE + 16);
                    cell.getStyleClass().add("gallery-cell");
                    if (idx == currentImageIndex) {
                        cell.getStyleClass().add("gallery-cell-selected");
                    }

                    StackPane imgBox = new StackPane();
                    imgBox.getStyleClass().add("gallery-thumb");
                    imgBox.setPrefSize(GALLERY_THUMB_SIZE, GALLERY_THUMB_SIZE);
                    imgBox.setMinSize(GALLERY_THUMB_SIZE, GALLERY_THUMB_SIZE);
                    imgBox.setMaxSize(GALLERY_THUMB_SIZE, GALLERY_THUMB_SIZE);

                    ImageView iv = new ImageView();
                    iv.setPreserveRatio(true);
                    iv.setFitWidth(GALLERY_THUMB_SIZE - 4);
                    iv.setFitHeight(GALLERY_THUMB_SIZE - 4);
                    imgBox.getChildren().add(iv);

                    Label nameLabel = new Label(imageFile.getName());
                    nameLabel.getStyleClass().add("gallery-label");
                    nameLabel.setMaxWidth(GALLERY_THUMB_SIZE + 12);
                    nameLabel.setTextOverrun(OverrunStyle.CENTER_ELLIPSIS);

                    cell.getChildren().addAll(imgBox, nameLabel);
                    cell.setOnMouseClicked(event -> {
                        currentImageIndex = cellIndex;
                        galleryViewButton.setSelected(false);
                        toggleGalleryView();
                        try { displayCurrentImage(); } catch (Exception ex) { ex.printStackTrace(); }
                        setupKeyboardFocus();
                        event.consume();
                    });
                    cell.setCursor(javafx.scene.Cursor.HAND);

                    Image cached = imageService.getCachedThumbnail(imageFile);
                    if (cached != null) {
                        iv.setImage(cached);
                    } else if (!imageService.isThumbnailFailed(imageFile)) {
                        imageService.submitThumbnailTask(() -> {
                            try {
                                Image thumb = imageService.loadThumbnail(imageFile);
                                if (thumb != null) Platform.runLater(() -> iv.setImage(thumb));
                            } catch (Exception ex) {
                                System.err.println("Gallery: thumbnail load failed for " + imageFile.getName());
                            }
                        });
                    }
                    row.getChildren().add(cell);
                }
                setGraphic(row);
            }
        });

        galleryListView.widthProperty().addListener((obs, o, n) -> {
            if (!galleryViewActive || currentImages == null || n.doubleValue() <= 0) return;
            int cols = Math.max(1, (int)(n.doubleValue() / (GALLERY_THUMB_SIZE + 16)));
            if (cols != galleryColumns) {
                galleryColumns = cols;
                refreshGalleryItems();
            }
        });
    }

    private void refreshGalleryItems() {
        if (currentImages == null) return;
        int rows = (int) Math.ceil((double) currentImages.size() / galleryColumns);
        List<Integer> items = new ArrayList<>();
        for (int r = 0; r < rows; r++) items.add(r * galleryColumns);
        galleryListView.setItems(javafx.collections.FXCollections.observableArrayList(items));
    }

    private void toggleGalleryView() {
        galleryViewActive = galleryViewButton.isSelected();
        if (galleryViewActive) {
            verticalSplitPane.setVisible(false);
            verticalSplitPane.setManaged(false);
            galleryListView.setVisible(true);
            galleryListView.setManaged(true);
            populateGallery();
        } else {
            galleryListView.setVisible(false);
            galleryListView.setManaged(false);
            verticalSplitPane.setVisible(true);
            verticalSplitPane.setManaged(true);
            lastThumbnailStateKey = "";
            updateThumbnails();
        }
    }

    private void populateGallery() {
        if (currentImages == null || currentImages.isEmpty()) {
            galleryListView.setItems(javafx.collections.FXCollections.emptyObservableList());
            galleryImageCount = 0;
            return;
        }
        double listWidth = galleryListView.getWidth();
        if (listWidth > 0) {
            galleryColumns = Math.max(1, (int)(listWidth / (GALLERY_THUMB_SIZE + 16)));
        }
        galleryImageCount = currentImages.size();
        refreshGalleryItems();
        Platform.runLater(this::scrollGalleryToSelected);
    }

    private void updateGallerySelection() {
        galleryListView.refresh();
        scrollGalleryToSelected();
    }

    private void scrollGalleryToSelected() {
        if (currentImages == null || currentImageIndex < 0) return;
        int row = currentImageIndex / Math.max(1, galleryColumns);
        galleryListView.scrollTo(row);
    }

    // ── Thumbnail Strip ──────────────────────────────────────────────────────────

    private void updateThumbnails() {
        if (galleryViewActive) return; // gallery owns the display; skip strip updates
        if (currentImages == null || currentImages.isEmpty()) {
            thumbnailBox.getChildren().clear();
            lastThumbnailStateKey = "";
            return;
        }

        double width = thumbnailBox.getWidth();
        double height = thumbnailBox.getHeight();
        double thumbSize;

        if (height <= 0) {
            thumbSize = configService.getConfig().getThumbnailSize();
        } else {
            thumbSize = Math.max(40.0, height - 10.0);
        }

        int targetCapacity;
        if (width <= 0) {
            targetCapacity = configService.getConfig().getThumbnailCount();
        } else {
            double spacing = 3.0; // Spacing configured in main.fxml HBox spacing="3.0"
            double selectedSize = thumbSize;
            double otherSize = thumbSize * 0.7;
            double margin = 20.0; // Minimal safety margin since thumbnailBox doesn't include the pin button
            double availableWidth = width - margin;
            
            // selectedSize + (K - 1) * (otherSize + spacing) <= availableWidth
            targetCapacity = 1 + Math.max(0, (int) ((availableWidth - selectedSize) / (otherSize + spacing)));
        }

        // De-duplicate layout updates to prevent flickering and performance overhead
        String stateKey = currentSourceFolder + "_" + currentImageIndex + "_" + targetCapacity + "_" + (int) thumbSize + "_" + currentImages.size();
        if (stateKey.equals(lastThumbnailStateKey)) {
            return;
        }
        lastThumbnailStateKey = stateKey;

        thumbnailBox.getChildren().clear();

        int totalImages = currentImages.size();
        int targetSize = Math.min(targetCapacity, totalImages);
        
        // Sliding window calculation to fill full width at boundaries
        int startIndex = currentImageIndex - (targetSize - 1) / 2;
        if (startIndex < 0) {
            startIndex = 0;
        }
        int endIndex = startIndex + targetSize - 1;
        if (endIndex >= totalImages) {
            endIndex = totalImages - 1;
            startIndex = Math.max(0, endIndex - targetSize + 1);
        }

        for (int i = startIndex; i <= endIndex; i++) {
            ImageFile imageFile = currentImages.get(i);

            StackPane container = new StackPane();
            container.getStyleClass().add("thumbnail-image");
            double thumbBoxheight = thumbSize;
            if (i == currentImageIndex) {
                container.getStyleClass().add("thumbnail-selected");
            } else {
                thumbBoxheight = thumbBoxheight * 0.7;
            }

            container.setMaxSize(thumbBoxheight, thumbBoxheight);
            container.setMinSize(thumbBoxheight, thumbBoxheight);
            container.setPrefSize(thumbBoxheight, thumbBoxheight);

            ImageView thumbnail = new ImageView();
            thumbnail.setPreserveRatio(true);
            
            double imageFitSize = (i == currentImageIndex) ? (thumbBoxheight - 8.0) : (thumbBoxheight - 2.0);
            thumbnail.setFitHeight(imageFitSize);
            thumbnail.setFitWidth(imageFitSize);

            container.getChildren().add(thumbnail);

            // Add indicator badge overlay
            if (imageFile.isVideoFile()) {
                StackPane videoBadge = new StackPane();
                videoBadge.getStyleClass().add("thumbnail-video-badge");

                Polygon playTriangle = new Polygon(
                    0.0, 0.0,
                    0.0, 8.0,
                    7.0, 4.0
                );
                playTriangle.setFill(javafx.scene.paint.Color.WHITE);

                videoBadge.getChildren().add(playTriangle);
                StackPane.setAlignment(videoBadge, Pos.BOTTOM_RIGHT);
                StackPane.setMargin(videoBadge, new Insets(4));
                container.getChildren().add(videoBadge);
            }

            // Navigate to image on click
            final int targetIndex = i;
            container.setOnMouseClicked(event -> {
                currentImageIndex = targetIndex;
                displayCurrentImage();
                setupKeyboardFocus();
                event.consume();
            });
            container.setCursor(javafx.scene.Cursor.HAND);

            thumbnailBox.getChildren().add(container);

            Image cachedThumb = imageService.getCachedThumbnail(imageFile);
            if (cachedThumb != null) {
                thumbnail.setImage(cachedThumb);
            } else if (!imageService.isThumbnailFailed(imageFile)) {
                // Set initial placeholder if video
                if (imageFile.isVideoFile()) {
                    try (java.io.InputStream fis = FastVideoThumbnailUtil.class.getResourceAsStream("/video.png")) {
                        if (fis != null) {
                            thumbnail.setImage(new Image(fis, 200, 0, true, false));
                        }
                    } catch (Exception e) {
                        // ignore
                    }
                }

                // Load thumbnail asynchronously
                final ImageView finalThumbnail = thumbnail;
                Task<Image> loadThumbTask = new Task<>() {
                    @Override
                    protected Image call() throws Exception {
                        return imageService.loadThumbnail(imageFile);
                    }
                };
                loadThumbTask.setOnSucceeded(e -> {
                    Image thumbImg = loadThumbTask.getValue();
                    if (thumbImg != null) {
                        finalThumbnail.setImage(thumbImg);
                        thumbnailBox.requestLayout();
                    }
                });
                loadThumbTask.setOnFailed(e -> {
                    System.err.println("Failed to load thumbnail for: " + imageFile.getName());
                });
                imageService.submitThumbnailTask(loadThumbTask);
            }
        }
    }

    private void updateMetadataPanel() {
        if (metadataGridPane == null) return;
        metadataGridPane.getChildren().clear();
        if (currentImages == null || currentImages.isEmpty() || currentImageIndex < 0 || currentImageIndex >= currentImages.size()) {
            return;
        }

        ImageFile currentImageFile = currentImages.get(currentImageIndex);
        // Get metadata map from cache or load it
        Map<String, String> cachedMetadata = imageService.getOrLoadMetadata(currentImageFile);
        Map<String, String> metadata = new LinkedHashMap<>(cachedMetadata);

        // Add dimensions if we have loaded the image/video
        if (!currentImageFile.isVideoFile()) {
            Image image = imageView.getImage();
            if (image != null && !image.isError()) {
                metadata.put("Dimensions", String.format("%.0f x %.0f", image.getWidth(), image.getHeight()));
            }
        } else if (currentMediaPlayer != null && currentMediaPlayer.player != null) {
            javafx.scene.media.Media media = currentMediaPlayer.player.getMedia();
            if (media != null) {
                // Dimensions might only be non-zero after ready state
                if (media.getWidth() > 0 && media.getHeight() > 0) {
                    metadata.put("Dimensions", String.format("%d x %d", media.getWidth(), media.getHeight()));
                }
                if (media.getDuration() != null && media.getDuration().greaterThan(javafx.util.Duration.ZERO)) {
                    double seconds = media.getDuration().toSeconds();
                    metadata.put("Duration", String.format("%.1f s", seconds));
                }
            }
        }

        int row = 0;
        for (Map.Entry<String, String> entry : metadata.entrySet()) {
            Label keyLabel = new Label(entry.getKey() + ":");
            keyLabel.getStyleClass().add("metadata-key");

            Label valueLabel = new Label(entry.getValue());
            valueLabel.setWrapText(true);
            valueLabel.getStyleClass().add("metadata-value");

            metadataGridPane.add(keyLabel, 0, row);
            metadataGridPane.add(valueLabel, 1, row);
            row++;
        }
    }

    private void navigateNext() {
        if (currentImages != null && currentImageIndex < currentImages.size() - 1) {
            currentImageIndex++;
            displayCurrentImage();
        }
    }

    private void navigatePrevious() {
        if (currentImages != null && currentImageIndex > 0) {
            currentImageIndex--;
            displayCurrentImage();
        }
    }

    private void moveToFolder(String hotkey, boolean archive) {
        ConfigSettings config = configService.getConfig();
        String folderPath = config.getFolderPath(hotkey);

        if (folderPath == null || folderPath.trim().isEmpty()) {
            showAlert("Configuration Error",
                    "Folder for hotkey '" + hotkey + "' is not configured. Please configure folders first.");
            return;
        }

        File destinationFolder = new File(folderPath);
        if (!destinationFolder.exists()) {
            if (!destinationFolder.mkdirs()) {
                showAlert("Error", "Failed to create destination folder: " + folderPath);
                return;
            }
        }
        if(archive)
            moveToArchive(destinationFolder);
        else
            moveCurrentImageTo(destinationFolder);
    }

    private void moveToArchive(File parent) {
        if (parent == null) {
            return;
        }

        File archiveFolder = new File(parent, "Archive");
        if (!archiveFolder.exists()) {
            if (!archiveFolder.mkdirs()) {
                showAlert("Error", "Failed to create Archive folder.");
                return;
            }
        }

        moveCurrentImageTo(archiveFolder);
    }

    private void moveCurrentImageTo(File destinationFolder) {
        if (currentImages == null || currentImageIndex < 0 || currentImageIndex >= currentImages.size()) {
            return;
        }

        ImageFile currentImageFile = currentImages.get(currentImageIndex);
        File sourceFile = currentImageFile.getFile();

        // Intercept for Staging Mode
        String mode = configService.getConfig().getActionMode();
        if ("STAGED_MOVE".equals(mode) || "STAGED_COPY".equals(mode)) {
            StagedAction.Type actionType = "STAGED_MOVE".equals(mode) ? StagedAction.Type.MOVE : StagedAction.Type.COPY;
            StagedAction stagedAction = new StagedAction(currentImageFile, sourceFile, destinationFolder, actionType, currentImageIndex);
            stagedActions.add(stagedAction);
            updateStagedCount();
            
            lastAction.setText("Staged [" + (actionType == StagedAction.Type.MOVE ? "Move" : "Copy") + "] to " + destinationFolder.getName());
            
            clearVideo();
            currentImages.remove(currentImageIndex);

            if (currentImageIndex >= currentImages.size() && !currentImages.isEmpty()) {
                currentImageIndex = currentImages.size() - 1;
            }

            if (autoAdvanceCheckBox.isSelected()) {
                if (!currentImages.isEmpty()) {
                    displayCurrentImage();
                } else {
                    imageView.setImage(null);
                    updateStatusBar();
                    showAlert("Complete", "All images sorted/staged!");
                }
            } else {
                imageView.setImage(null);
                clearVideo();
                currentFileLabel.setText("File staged. Press Arrow keys to navigate.");
            }
            return;
        }

        boolean isCopyMode = "COPY".equals(mode);
        File destinationFile = new File(destinationFolder, sourceFile.getName());

        int counter = 1;
        while (destinationFile.exists()) {
            String name = sourceFile.getName();
            String baseName = name.substring(0, name.lastIndexOf('.'));
            String extension = name.substring(name.lastIndexOf('.'));
            destinationFile = new File(destinationFolder, baseName + "_" + counter + extension);
            counter++;
        }

        if (!isCopyMode) {
            addLastAction(new LastAction(LastAction.ActionType.MOVE, sourceFile, destinationFile));
        }

        clearVideo();
        imageService.clearCache(currentImageFile);
        boolean success = false;
        if (isCopyMode) {
            try {
                java.nio.file.Files.copy(sourceFile.toPath(), destinationFile.toPath(), 
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                success = true;
                lastAction.setText("Last Action: [Copied] " + sourceFile.getName() +" -> " + destinationFolder.getPath());
            } catch (Exception e) {
                showAlert("Error", "Failed to copy file: " + e.getMessage());
            }
        } else {
            try {
                java.nio.file.Files.move(sourceFile.toPath(), destinationFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                success = true;
            } catch (Exception e) {
                success = sourceFile.renameTo(destinationFile);
            }
            if (success) {
                lastAction.setText("Last Action: [Moved] " + sourceFile.getName() +" -> " + destinationFolder.getPath());
                System.out.println("Moved: " + sourceFile.getAbsolutePath() + " -> " + destinationFile.getAbsolutePath());
            }
        }

        if (success) {
            currentImages.remove(currentImageIndex);

            if (currentImageIndex >= currentImages.size() && !currentImages.isEmpty()) {
                currentImageIndex = currentImages.size() - 1;
            }

            if (autoAdvanceCheckBox.isSelected()) {
                if (!currentImages.isEmpty()) {
                    displayCurrentImage();
                } else {
                    imageView.setImage(null);
                    updateStatusBar();
                    showAlert("Complete", "All images have been sorted!");
                }
            } else {
                imageView.setImage(null);
                clearVideo();
                currentFileLabel.setText(isCopyMode ? "File copied. Press Arrow keys to navigate." : "File moved. Press Arrow keys to navigate.");
            }
        } else {
            if (!isCopyMode) {
                showAlert("Error", "Failed to move file to: " + destinationFolder.getPath());
            }
        }
    }

    private void deleteCurrentImage() {
        if (currentImages == null || currentImageIndex < 0 || currentImageIndex >= currentImages.size()) {
            return;
        }

        // Confirmation dialog
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Delete Image");
        alert.setHeaderText("Delete Current Image");
        alert.setContentText("Are you sure you want to delete this image? This action cannot be undone.");

        Optional<ButtonType> result = Optional.empty();
        if(configService.getConfig().isConfirmDelete()){
            result = alert.showAndWait();
        }
        if (!configService.getConfig().isConfirmDelete() || (result.isPresent() && result.get() == ButtonType.OK)) {
            ImageFile currentImageFile = currentImages.get(currentImageIndex);
            String trashFolderPath = configService.getConfig().getTrashFolderPath();

            if (trashFolderPath == null || trashFolderPath.trim().isEmpty()) {
                showAlert("Configuration Error", "Trash folder is not configured. Please configure it in the settings.");
                return;
            }

            File trashFolder = new File(trashFolderPath);
            if (!trashFolder.exists()) {
                if (!trashFolder.mkdirs()) {
                    showAlert("Error", "Failed to create trash folder: " + trashFolderPath);
                    return;
                }
            }

            File sourceFile = currentImageFile.getFile();
            File destinationFile = new File(trashFolder, sourceFile.getName());

            // Store last action
            addLastAction(new LastAction(LastAction.ActionType.DELETE, sourceFile, destinationFile));

            clearVideo();
            imageService.clearCache(currentImageFile);
            boolean deleteSuccess = false;
            try {
                java.nio.file.Files.move(sourceFile.toPath(), destinationFile.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                deleteSuccess = true;
            } catch (Exception e) {
                deleteSuccess = sourceFile.renameTo(destinationFile);
            }

            if (deleteSuccess) {
                lastAction.setText("Last Action: [Deleted] " + currentImageFile.getName());
                System.out.println("Last Action: [Deleted] "+currentImageFile.getFile().getAbsolutePath());
                // Remove from list
                currentImages.remove(currentImageIndex);

                // Adjust index
                if (currentImageIndex >= currentImages.size() && !currentImages.isEmpty()) {
                    currentImageIndex = currentImages.size() - 1;
                }

                if (autoAdvanceCheckBox.isSelected()) {
                    // Display next image
                    if (!currentImages.isEmpty()) {
                        displayCurrentImage();
                    } else {
                        imageView.setImage(null);
                        updateStatusBar();
                    }
                } else {
                    imageView.setImage(null);
                    clearVideo();
                    currentFileLabel.setText("File deleted. Press Arrow keys to navigate.");
                }
            } else {
                showAlert("Error", "Failed to move the image to the trash folder.");
            }
        }
    }

    private void clearVideo() {
        if (currentImages != null && currentImageIndex >= 0 && currentImageIndex < currentImages.size()) {
            ImageFile current = currentImages.get(currentImageIndex);
            imageService.clearCache(current);
        }
        if (currentMediaPlayer != null) {
            currentMediaPlayer.dispose();
            currentMediaPlayer = null;
        }
    }

    private void addLastAction(LastAction action) {
        if (lastActionInfo.size() >= configService.getConfig().getUndoSize()) {
            lastActionInfo.removeLast();
        }
        lastActionInfo.addFirst(action);
    }

    private void undoLastAction() {
        if (!stagedActions.isEmpty()) {
            StagedAction lastStaged = stagedActions.remove(stagedActions.size() - 1);
            updateStagedCount();
            
            if (currentImages != null) {
                int index = Math.min(lastStaged.getOriginalIndex(), currentImages.size());
                currentImages.add(index, lastStaged.getImageFile());
                currentImageIndex = index;
                try {
                    displayCurrentImage();
                } catch (Exception e) {
                    e.printStackTrace();
                }
                lastAction.setText("Last Action: [Undo Staged] " + lastStaged.getSourceFile().getName());
            }
            return;
        }

        if (lastActionInfo.isEmpty()) {
            lastAction.setText("Last Action: No action to undo.");
            return;
        }

        LastAction lastActionToUndo = lastActionInfo.removeFirst();

        switch (lastActionToUndo.getActionType()) {
            case MOVE:
                File sourceFile = lastActionToUndo.getDestinationFile();
                File destinationFolder = lastActionToUndo.getSourceFile().getParentFile();
                File destFile = new File(destinationFolder, sourceFile.getName());
                if (sourceFile.renameTo(destFile)) {
                    lastAction.setText("Last Action: [Undo Move] " + sourceFile.getName());
                    System.out.println("Last Action: [Undo Move] "+sourceFile.getAbsolutePath()+" -> "+destFile.getAbsolutePath());
                    loadImagesFromFolder(currentSourceFolder); // Reload to refresh the list
                } else {
                    showAlert("Error", "Failed to undo move action.");
                }
                break;
            case DELETE:
                File fileToRestore = lastActionToUndo.getDestinationFile();
                File originalLocation = lastActionToUndo.getSourceFile().getParentFile();
                File destToRestore = new File(originalLocation, fileToRestore.getName());
                if (fileToRestore.renameTo(destToRestore)) {
                    lastAction.setText("Last Action: [Restored] " + fileToRestore.getName());
                    System.out.println("Last Action: [Restored] "+fileToRestore.getAbsolutePath()+" -> "+destToRestore.getAbsolutePath());
                    loadImagesFromFolder(currentSourceFolder); // Reload to refresh the list
                } else {
                    showAlert("Error", "Failed to restore the deleted file.");
                }
                break;
        }
    }


    private void openConfigDialog(int tabIndex) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/imagesorter/view/config.fxml"));
            Parent root = loader.load();

            Stage configStage = new Stage();
            configStage.setTitle("Settings");
            configStage.setScene(new Scene(root, 600, 800)); // Increased height
            configStage.initModality(Modality.APPLICATION_MODAL);
            if (mediaContainer.getScene() != null && mediaContainer.getScene().getWindow() != null) {
                configStage.initOwner(mediaContainer.getScene().getWindow());
            }

            ConfigController configController = loader.getController();
            configController.selectTab(tabIndex);
            configController.setOnConfigSaved(() -> {
                updateHotkeyList();
                imageView.setSmooth(configService.getConfig().isSmooth());
                imageService.clearImageCache();
                imageService.clearVideoPlayerCache();
                try {
                    displayCurrentImage();
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            });

            configStage.showAndWait();

        } catch (Exception e) {
            showAlert("Error", "Failed to open configuration dialog: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void updateHotkeyList() {
        allHotkeyDisplays.clear();
        ConfigSettings config = configService.getConfig();

        // Add numbers 1-9
        for (int i = 1; i <= 9; i++) {
            addHotKeyDisplay(config, String.valueOf(i), i);
        }

        // Add letters a-z
        for (char c = 'a'; c <= 'z'; c++) {
            addHotKeyDisplay(config, String.valueOf(c), c);
        }

        filterHotkeyList();
    }

    private void addHotKeyDisplay(ConfigSettings config, String s, int i) {
        String hotkey = s;
        String path = config.getFolderPath(hotkey);
        if (path != null && !path.trim().isEmpty()) {
            String displayText = String.format("[%s] %s", hotkey, path);
            allHotkeyDisplays.add(displayText);
        }
    }

    private void filterHotkeyList() {
        if (hotkeyListView == null) return;
        String query = shortcutSearchField != null && shortcutSearchField.getText() != null
                ? shortcutSearchField.getText().trim().toLowerCase() : "";

        hotkeyListView.getItems().clear();
        for (String item : allHotkeyDisplays) {
            if (query.isEmpty() || item.toLowerCase().contains(query)) {
                hotkeyListView.getItems().add(item);
            }
        }
    }

    private void updateStatusBar() {
        if (currentImages == null || currentImages.isEmpty()) {
            currentFileLabel.setText("No images loaded");
            progressLabel.setText("Image 0 / 0");
//            remainingLabel.setText("Remaining: 0");
            progressBar.setProgress(0);
        } else {
            ImageFile currentImageFile = currentImages.get(currentImageIndex);
            String text = String.format("Current File: %s, Size: %s", currentImageFile.getName(), humanReadableByteCountSI(currentImageFile.getFile().length()));
            currentFileLabel.setText(text);

            int totalOriginal = currentImages.size();
            progressLabel.setText(String.format("Image %d / %d",
                    currentImageIndex + 1, currentImages.size()));
//            remainingLabel.setText("Remaining: " + currentImages.size());

            if (totalOriginal > 0) {
                double progress = (double) currentImageIndex / totalOriginal;
                progressBar.setProgress(progress);
            }
            memoryUsage.setText("Mem:"+ MemUtils.printHeapUsage());
        }
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void setupNewFeatures() {
        ConfigSettings config = configService.getConfig();

        // 1. Setup Bookmarks Menu
        refreshBookmarksMenu();
        addBookmarkMenuItem.setOnAction(e -> {
            if (currentSourceFolder != null) {
                String path = currentSourceFolder.getAbsolutePath();
                List<String> bookmarks = config.getBookmarkedFolders();
                if (!bookmarks.contains(path)) {
                    bookmarks.add(path);
                    configService.saveConfig();
                    refreshBookmarksMenu();
                    lastAction.setText("Added bookmark: " + currentSourceFolder.getName());
                }
            } else {
                showAlert("Info", "Please open a folder first to add it to bookmarks.");
            }
        });
        removeBookmarkMenuItem.setOnAction(e -> {
            List<String> bookmarks = config.getBookmarkedFolders();
            if (bookmarks == null || bookmarks.isEmpty()) {
                showAlert("Info", "No bookmarks to remove.");
                return;
            }
            ChoiceDialog<String> dialog = new ChoiceDialog<>(bookmarks.get(0), bookmarks);
            dialog.setTitle("Remove Bookmark");
            dialog.setHeaderText("Select a bookmark to remove:");
            dialog.setContentText("Bookmark:");
            Optional<String> result = dialog.showAndWait();
            result.ifPresent(selected -> {
                bookmarks.remove(selected);
                configService.saveConfig();
                refreshBookmarksMenu();
                lastAction.setText("Removed bookmark: " + selected);
            });
        });

        // 2. Setup Action Mode Menu Items
        ToggleGroup actionModeGroup = new ToggleGroup();
        actionModeMoveMenuItem.setToggleGroup(actionModeGroup);
        actionModeCopyMenuItem.setToggleGroup(actionModeGroup);
        actionModeStagedMoveMenuItem.setToggleGroup(actionModeGroup);
        actionModeStagedCopyMenuItem.setToggleGroup(actionModeGroup);

        String currentMode = config.getActionMode();
        if ("COPY".equals(currentMode)) {
            actionModeCopyMenuItem.setSelected(true);
        } else if ("STAGED_MOVE".equals(currentMode)) {
            actionModeStagedMoveMenuItem.setSelected(true);
        } else if ("STAGED_COPY".equals(currentMode)) {
            actionModeStagedCopyMenuItem.setSelected(true);
        } else {
            actionModeMoveMenuItem.setSelected(true);
        }

        actionModeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                String configMode = "MOVE";
                boolean isStaged = false;
                if (newVal == actionModeCopyMenuItem) {
                    configMode = "COPY";
                } else if (newVal == actionModeStagedMoveMenuItem) {
                    configMode = "STAGED_MOVE";
                    isStaged = true;
                } else if (newVal == actionModeStagedCopyMenuItem) {
                    configMode = "STAGED_COPY";
                    isStaged = true;
                }
                config.setActionMode(configMode);
                configService.saveConfig();

                batchControlsBox.setVisible(isStaged);
                batchControlsBox.setManaged(isStaged);
                updateStagedCount();
            }
        });
        
        boolean isStagedInit = "STAGED_MOVE".equals(currentMode) || "STAGED_COPY".equals(currentMode);
        batchControlsBox.setVisible(isStagedInit);
        batchControlsBox.setManaged(isStagedInit);

        commitBatchButton.setOnAction(e -> commitBatch());
        clearBatchButton.setOnAction(e -> clearBatch());

        // 3. Setup Slideshow Menu Items
        ToggleGroup intervalGroup = new ToggleGroup();
        interval1sMenuItem.setToggleGroup(intervalGroup);
        interval2sMenuItem.setToggleGroup(intervalGroup);
        interval3sMenuItem.setToggleGroup(intervalGroup);
        interval5sMenuItem.setToggleGroup(intervalGroup);
        interval10sMenuItem.setToggleGroup(intervalGroup);
        intervalCustomMenuItem.setToggleGroup(intervalGroup);

        intervalGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                if (newVal == interval1sMenuItem) {
                    slideshowInterval = 1;
                } else if (newVal == interval2sMenuItem) {
                    slideshowInterval = 2;
                } else if (newVal == interval3sMenuItem) {
                    slideshowInterval = 3;
                } else if (newVal == interval5sMenuItem) {
                    slideshowInterval = 5;
                } else if (newVal == interval10sMenuItem) {
                    slideshowInterval = 10;
                } else if (newVal == intervalCustomMenuItem) {
                    TextInputDialog dialog = new TextInputDialog(String.valueOf(slideshowInterval));
                    dialog.setTitle("Custom Slideshow Interval");
                    dialog.setHeaderText("Set custom slideshow interval in seconds:");
                    dialog.setContentText("Interval (seconds):");
                    Optional<String> result = dialog.showAndWait();
                    if (result.isPresent()) {
                        try {
                            int customVal = Integer.parseInt(result.get());
                            if (customVal > 0) {
                                slideshowInterval = customVal;
                                intervalCustomMenuItem.setText("Custom (" + customVal + "s)");
                            } else {
                                showAlert("Error", "Interval must be greater than 0.");
                                interval3sMenuItem.setSelected(true);
                            }
                        } catch (NumberFormatException nfe) {
                            showAlert("Error", "Invalid number format.");
                            interval3sMenuItem.setSelected(true);
                        }
                    } else {
                        interval3sMenuItem.setSelected(true);
                    }
                }
                
                if (isSlideshowPlaying) {
                    startSlideshow();
                }
            }
        });

        // 4. Setup Appearance Menu
        ToggleGroup appearanceGroup = new ToggleGroup();
        java.util.List<RadioMenuItem> allAppearanceItems = java.util.Arrays.asList(
            themePrimerLightMenuItem, themePrimerDarkMenuItem,
            themeNordLightMenuItem, themeNordDarkMenuItem,
            themeCupertinoLightMenuItem, themeCupertinoDarkMenuItem,
            themeDraculaMenuItem
        );
        allAppearanceItems.forEach(item -> item.setToggleGroup(appearanceGroup));

        String savedTheme = config.getTheme();
        RadioMenuItem toSelect = allAppearanceItems.stream()
            .filter(item -> item.getText().equals(savedTheme))
            .findFirst()
            .orElse(themeCupertinoDarkMenuItem);
        toSelect.setSelected(true);

        appearanceGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal instanceof RadioMenuItem) {
                String appearance = ((RadioMenuItem) newVal).getText();
                config.setTheme(appearance);
                configService.saveConfig();
                com.imagesorter.ImageSorterApp.applyAppearance(appearance, mediaContainer.getScene());
                lastAction.setText("Appearance: " + appearance);
            }
        });

        // 5. Gallery view toggle
        galleryViewButton.setOnAction(e -> toggleGalleryView());
        setupGalleryListView();

        // Initialize UI from config
        syncSortingUI();
    }

    private void syncSortingUI() {
        if (isUpdatingSortingUI) return;
        isUpdatingSortingUI = true;
        try {
            String activeField = configService.getConfig().getSortField();
            String activeOrder = configService.getConfig().getSortOrder();

            switch (activeField) {
                case "Date Created":
                    if (btnSortByCreated != null) btnSortByCreated.setSelected(true);
                    break;
                case "Date Modified":
                    if (btnSortByModified != null) btnSortByModified.setSelected(true);
                    break;
                case "Size":
                    if (btnSortBySize != null) btnSortBySize.setSelected(true);
                    break;
                case "Name":
                default:
                    if (btnSortByName != null) btnSortByName.setSelected(true);
                    break;
            }

            if ("Descending".equals(activeOrder)) {
                if (btnSortDesc != null) btnSortDesc.setSelected(true);
            } else {
                if (btnSortAsc != null) btnSortAsc.setSelected(true);
            }
        } finally {
            isUpdatingSortingUI = false;
        }
    }

    private void refreshBookmarksMenu() {
        bookmarksMenu.getItems().clear();
        bookmarksMenu.getItems().addAll(addBookmarkMenuItem, removeBookmarkMenuItem, bookmarksSeparator);
        
        List<String> bookmarks = configService.getConfig().getBookmarkedFolders();
        if (bookmarks == null || bookmarks.isEmpty()) {
            MenuItem emptyItem = new MenuItem("No Bookmarks Saved");
            emptyItem.setDisable(true);
            bookmarksMenu.getItems().add(emptyItem);
        } else {
            for (String path : bookmarks) {
                File file = new File(path);
                MenuItem item = new MenuItem(file.getName() + " (" + path + ")");
                item.setOnAction(e -> {
                    currentImageIndex = 0;
                    loadImagesFromFolder(file);
                });
                bookmarksMenu.getItems().add(item);
            }
        }
    }

    private void startSlideshow() {
        if (slideshowTimeline != null) {
            slideshowTimeline.stop();
        }
        slideshowTimeline = new Timeline(new KeyFrame(Duration.seconds(slideshowInterval), e -> {
            if (currentImages != null && !currentImages.isEmpty()) {
                if (currentImageIndex < currentImages.size() - 1) {
                    currentImageIndex++;
                } else {
                    currentImageIndex = 0;
                }
                displayCurrentImage();
            }
        }));
        slideshowTimeline.setCycleCount(Timeline.INDEFINITE);
        slideshowTimeline.play();
        isSlideshowPlaying = true;
        if (slideshowActionIcon != null) {
            slideshowActionIcon.setContent("M6 19h4V5H6v14zm8-14v14h4V5h-4z"); // Pause icon
        }
        if (slideshowActionTooltip != null) {
            slideshowActionTooltip.setText("Pause Slideshow (F5)");
        }
        lastAction.setText("Slideshow started with interval: " + slideshowInterval + "s");
    }

    private void stopSlideshow() {
        if (slideshowTimeline != null) {
            slideshowTimeline.stop();
            slideshowTimeline = null;
        }
        isSlideshowPlaying = false;
        if (slideshowActionIcon != null) {
            slideshowActionIcon.setContent("M8 5v14l11-7z"); // Play icon
        }
        if (slideshowActionTooltip != null) {
            slideshowActionTooltip.setText("Play Slideshow (F5)");
        }
        lastAction.setText("Slideshow paused.");
    }

    private void updateStagedCount() {
        if (stagedCountLabel != null) {
            stagedCountLabel.setText("Staged: " + stagedActions.size());
        }
    }

    private void clearBatch() {
        if (stagedActions.isEmpty()) return;
        
        stagedActions.sort(Comparator.comparingInt(StagedAction::getOriginalIndex));
        for (StagedAction action : stagedActions) {
            if (!currentImages.contains(action.getImageFile())) {
                currentImages.add(Math.min(action.getOriginalIndex(), currentImages.size()), action.getImageFile());
            }
        }
        stagedActions.clear();
        updateStagedCount();
        displayCurrentImage();
        lastAction.setText("Cleared staged batch queue.");
    }

    private void commitBatch() {
        if (stagedActions.isEmpty()) {
            showAlert("Info", "No staged actions to commit.");
            return;
        }

        progressBar.setVisible(true);
        progressBar.setProgress(0);
        
        List<StagedAction> actionsToProcess = new ArrayList<>(stagedActions);
        stagedActions.clear();
        updateStagedCount();

        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
        executor.submit(() -> {
            int total = actionsToProcess.size();
            int successCount = 0;
            
            for (int i = 0; i < total; i++) {
                StagedAction action = actionsToProcess.get(i);
                final double progress = (double) (i + 1) / total;
                
                boolean success = false;
                try {
                    File source = action.getSourceFile();
                    File destDir = action.getDestinationFolder();
                    if (!destDir.exists()) {
                        destDir.mkdirs();
                    }
                    
                    File destinationFile = new File(destDir, source.getName());
                    int counter = 1;
                    while (destinationFile.exists()) {
                        String name = source.getName();
                        int dotIdx = name.lastIndexOf('.');
                        String baseName = dotIdx > 0 ? name.substring(0, dotIdx) : name;
                        String extension = dotIdx > 0 ? name.substring(dotIdx) : "";
                        destinationFile = new File(destDir, baseName + "_" + counter + extension);
                        counter++;
                    }

                    if (action.getType() == StagedAction.Type.MOVE) {
                        success = source.renameTo(destinationFile);
                    } else {
                        java.nio.file.Files.copy(source.toPath(), destinationFile.toPath(), 
                                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        success = true;
                    }
                } catch (Exception e) {
                    System.err.println("Failed staged action: " + e.getMessage());
                }

                if (success) {
                    successCount++;
                }
                
                Platform.runLater(() -> {
                    progressBar.setProgress(progress);
                });
            }

            final int finalSuccess = successCount;
            Platform.runLater(() -> {
                progressBar.setVisible(false);
                progressBar.setProgress(0);
                showAlert("Batch Completed", "Successfully processed " + finalSuccess + " of " + total + " actions.");
                loadImagesFromFolder(currentSourceFolder);
            });
        });
        executor.shutdown();
    }

    private void toggleFullScreen() {
        Scene scene = mediaContainer.getScene();
        if (scene != null) {
            Stage stage = (Stage) scene.getWindow();
            if (stage != null) {
                stage.setFullScreen(!stage.isFullScreen());
            }
        }
    }

    private void setupFullScreenListener() {
        if (isFullScreenListenerRegistered) return;
        Scene scene = mediaContainer.getScene();
        if (scene == null) {
            mediaContainer.sceneProperty().addListener((obs, oldScene, newScene) -> {
                if (newScene != null) {
                    setupFullScreenListener();
                }
            });
            return;
        }
        
        Stage stage = (Stage) scene.getWindow();
        if (stage == null) {
            scene.windowProperty().addListener((obs, oldWin, newWin) -> {
                if (newWin != null) {
                    setupFullScreenListener();
                }
            });
            return;
        }
        
        isFullScreenListenerRegistered = true;
        
        stage.fullScreenProperty().addListener((obs, wasFS, isFS) -> {
            if (isFS) {
                wasLeftVisibleBeforeFS = horizontalSplitPane.getItems().contains(leftVBox);
                wasRightVisibleBeforeFS = horizontalSplitPane.getItems().contains(rightVBox);
                wasThumbnailVisibleBeforeFS = verticalSplitPane.getItems().contains(thumbnailContainer);
                
                if (wasLeftVisibleBeforeFS && (pinLeftButton == null || !pinLeftButton.isSelected())) {
                    horizontalSplitPane.getItems().remove(leftVBox);
                }
                if (wasRightVisibleBeforeFS && (pinRightButton == null || !pinRightButton.isSelected())) {
                    horizontalSplitPane.getItems().remove(rightVBox);
                }
                if (wasThumbnailVisibleBeforeFS && (pinThumbnailButton == null || !pinThumbnailButton.isSelected())) {
                    verticalSplitPane.getItems().remove(thumbnailContainer);
                }
                lastAction.setText("Entered Full Screen. Move mouse to screen edges to reveal panels.");
            } else {
                if (wasLeftVisibleBeforeFS && !horizontalSplitPane.getItems().contains(leftVBox)) {
                    horizontalSplitPane.getItems().add(0, leftVBox);
                }
                if (wasRightVisibleBeforeFS && !horizontalSplitPane.getItems().contains(rightVBox)) {
                    horizontalSplitPane.getItems().add(rightVBox);
                }
                if (wasThumbnailVisibleBeforeFS && !verticalSplitPane.getItems().contains(thumbnailContainer)) {
                    verticalSplitPane.getItems().add(0, thumbnailContainer);
                }
                
                // Restore split pane divider positions based on which panels are visible
                int count = horizontalSplitPane.getItems().size();
                if (count == 3) {
                    horizontalSplitPane.setDividerPositions(0.25, 0.75);
                } else if (count == 2) {
                    if (horizontalSplitPane.getItems().contains(leftVBox)) {
                        horizontalSplitPane.setDividerPosition(0, 0.25);
                    } else {
                        horizontalSplitPane.setDividerPosition(0, 0.75);
                    }
                }
                
                if (verticalSplitPane.getItems().contains(thumbnailContainer)) {
                    verticalSplitPane.setDividerPosition(0, 0.1);
                }
            }
        });

        scene.addEventFilter(MouseEvent.MOUSE_MOVED, event -> {
            double mouseX = event.getSceneX();
            double mouseY = event.getSceneY();
            double width = scene.getWidth();

            // 4. Top bar hover reveal / auto-hide when explicitly hidden (works in both windowed and full screen)
            if (topBarExplicitlyHidden && topBar != null) {
                boolean isTopShowing = topBar.isVisible();
                if (!isTopShowing && mouseY <= 15) {
                    topBar.setVisible(true);
                    topBar.setManaged(true);
                } else if (isTopShowing && mouseY > 60) {
                    boolean isMenuShowing = mainMenuBar != null && mainMenuBar.getMenus().stream().anyMatch(Menu::isShowing);
                    boolean isSortShowing = sortActionButton != null && sortActionButton.isShowing();
                    if (!isMenuShowing && !isSortShowing) {
                        topBar.setVisible(false);
                        topBar.setManaged(false);
                    }
                }
            }

            if (stage.isFullScreen()) {
                // Fallback widths / heights to handle layout delay
                double leftWidth = leftVBox.getWidth() > 0 ? leftVBox.getWidth() : leftVBox.getPrefWidth();
                double rightWidth = rightVBox.getWidth() > 0 ? rightVBox.getWidth() : rightVBox.getPrefWidth();
                double thumbnailHeight = thumbnailContainer.getHeight() > 0 ? thumbnailContainer.getHeight() : 100.0;

                // 1. Left view hover reveal / auto-hide
                boolean isLeftShowing = horizontalSplitPane.getItems().contains(leftVBox);
                boolean isLeftPinned = pinLeftButton != null && pinLeftButton.isSelected();
                if (!isLeftShowing && mouseX <= 15) {
                    horizontalSplitPane.getItems().add(0, leftVBox);
                    if (horizontalSplitPane.getItems().contains(rightVBox)) {
                        horizontalSplitPane.setDividerPositions(0.2, 0.8);
                    } else {
                        horizontalSplitPane.setDividerPosition(0, 0.2);
                    }
                } else if (isLeftShowing && !isLeftPinned && mouseX > leftWidth + 20) {
                    horizontalSplitPane.getItems().remove(leftVBox);
                }
                
                // 2. Right view hover reveal / auto-hide
                boolean isRightShowing = horizontalSplitPane.getItems().contains(rightVBox);
                boolean isRightPinned = pinRightButton != null && pinRightButton.isSelected();
                if (!isRightShowing && mouseX >= width - 15) {
                    horizontalSplitPane.getItems().add(rightVBox);
                    if (horizontalSplitPane.getItems().contains(leftVBox)) {
                        horizontalSplitPane.setDividerPositions(0.2, 0.8);
                    } else {
                        horizontalSplitPane.setDividerPosition(0, 0.8);
                    }
                } else if (isRightShowing && !isRightPinned && mouseX < width - rightWidth - 20) {
                    horizontalSplitPane.getItems().remove(rightVBox);
                }

                // 3. Top thumbnail box hover reveal / auto-hide
                boolean isThumbnailShowing = verticalSplitPane.getItems().contains(thumbnailContainer);
                boolean isThumbnailPinned = pinThumbnailButton != null && pinThumbnailButton.isSelected();
                if (!isThumbnailShowing && mouseY <= 15) {
                    verticalSplitPane.getItems().add(0, thumbnailContainer);
                    verticalSplitPane.setDividerPosition(0, 0.15);
                } else if (isThumbnailShowing && !isThumbnailPinned && mouseY > thumbnailHeight + 20) {
                    verticalSplitPane.getItems().remove(thumbnailContainer);
                }
            }
        });
    }

    private void setupTopBarAndHideButtons() {
        // Hide panel buttons
        if (hideLeftButton != null) {
            hideLeftButton.setOnAction(e -> toggleNodeVisibility(leftVBox));
        }
        if (hideRightButton != null) {
            hideRightButton.setOnAction(e -> toggleNodeVisibility(rightVBox));
        }
        if (hideTopButton != null) {
            hideTopButton.setOnAction(e -> {
                topBarExplicitlyHidden = true;
                toggleTopBarVisibility();
            });
        }

        // Top bar action buttons
        if (undoActionButton != null) {
            undoActionButton.setOnAction(e -> undoLastAction());
        }
        if (slideshowActionButton != null) {
            slideshowActionButton.setOnAction(e -> {
                if (isSlideshowPlaying) {
                    stopSlideshow();
                } else {
                    startSlideshow();
                }
            });
        }
        if (fullscreenActionButton != null) {
            fullscreenActionButton.setOnAction(e -> toggleFullScreen());
        }
        if (preferencesActionButton != null) {
            preferencesActionButton.setOnAction(e -> openConfigDialog(0));
        }

        // Initialize sortActionButton items
        if (sortActionButton != null) {
            btnSortByName = new RadioMenuItem("Name");
            btnSortByCreated = new RadioMenuItem("Date Created");
            btnSortByModified = new RadioMenuItem("Date Modified");
            btnSortBySize = new RadioMenuItem("File Size");
            btnSortAsc = new RadioMenuItem("Ascending");
            btnSortDesc = new RadioMenuItem("Descending");

            ToggleGroup btnSortFieldGroup = new ToggleGroup();
            btnSortByName.setToggleGroup(btnSortFieldGroup);
            btnSortByCreated.setToggleGroup(btnSortFieldGroup);
            btnSortByModified.setToggleGroup(btnSortFieldGroup);
            btnSortBySize.setToggleGroup(btnSortFieldGroup);

            ToggleGroup btnSortOrderGroup = new ToggleGroup();
            btnSortAsc.setToggleGroup(btnSortOrderGroup);
            btnSortDesc.setToggleGroup(btnSortOrderGroup);

            sortActionButton.getItems().addAll(
                btnSortByName, btnSortByCreated, btnSortByModified, btnSortBySize,
                new SeparatorMenuItem(),
                btnSortAsc, btnSortDesc
            );

            ConfigSettings config = configService.getConfig();

            btnSortFieldGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
                if (isUpdatingSortingUI || newVal == null) return;
                String field = "Name";
                if (newVal == btnSortByCreated) {
                    field = "Date Created";
                } else if (newVal == btnSortByModified) {
                    field = "Date Modified";
                } else if (newVal == btnSortBySize) {
                    field = "Size";
                }
                config.setSortField(field);
                configService.saveConfig();
                syncSortingUI();
                sortCurrentImages();
                lastAction.setText("Sorting changed to: " + field);
            });

            btnSortOrderGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
                if (isUpdatingSortingUI || newVal == null) return;
                String order = "Ascending";
                if (newVal == btnSortDesc) {
                    order = "Descending";
                }
                config.setSortOrder(order);
                configService.saveConfig();
                syncSortingUI();
                sortCurrentImages();
                lastAction.setText("Sort order changed to: " + order);
            });
        }
    }

    private void toggleTopBarVisibility() {
        if (topBar != null) {
            if (topBarExplicitlyHidden) {
                topBar.setVisible(true);
                topBar.setManaged(true);
                topBarExplicitlyHidden = false;
                if (toggleTopViewMenuItem != null) {
                    toggleTopViewMenuItem.setText("Hide Top Menu & Action Bar");
                }
            } else {
                topBar.setVisible(false);
                topBar.setManaged(false);
                topBarExplicitlyHidden = true;
                if (toggleTopViewMenuItem != null) {
                    toggleTopViewMenuItem.setText("Show Top Menu & Action Bar");
                }
            }
        }
    }

    private void applyRulesToFolder() {
        if (currentImages == null || currentImages.isEmpty()) {
            showAlert("Info", "No images loaded in the folder to sort.");
            return;
        }

        List<SortingRule> rules = configService.getConfig().getSortingRules();
        if (rules == null || rules.isEmpty()) {
            showAlert("Info", "No rules configured. Please configure sorting rules first.");
            return;
        }

        int count = 0;
        List<ImageFile> imagesCopy = new ArrayList<>(currentImages);

        for (ImageFile imgFile : imagesCopy) {
            File file = imgFile.getFile();
            String path = file.getAbsolutePath();
            
            String camera = "";
            try {
                com.drew.metadata.Metadata metadata = com.drew.imaging.ImageMetadataReader.readMetadata(file);
                com.drew.metadata.exif.ExifIFD0Directory ifd0Dir = metadata.getFirstDirectoryOfType(com.drew.metadata.exif.ExifIFD0Directory.class);
                if (ifd0Dir != null) {
                    String make = ifd0Dir.getString(com.drew.metadata.exif.ExifIFD0Directory.TAG_MAKE);
                    String model = ifd0Dir.getString(com.drew.metadata.exif.ExifIFD0Directory.TAG_MODEL);
                    camera = ((make != null ? make.trim() : "") + " " + (model != null ? model.trim() : "")).trim();
                }
            } catch (Exception ignored) {}

            for (SortingRule rule : rules) {
                if (rule.matches(path, file.getName(), camera)) {
                    File destDir = new File(rule.getDestinationFolder());
                    if (!destDir.exists()) {
                        destDir.mkdirs();
                    }
                    
                    File destFile = new File(destDir, file.getName());
                    int counter = 1;
                    while (destFile.exists()) {
                        String name = file.getName();
                        int lastDot = name.lastIndexOf('.');
                        String base = lastDot >= 0 ? name.substring(0, lastDot) : name;
                        String ext = lastDot >= 0 ? name.substring(lastDot) : "";
                        destFile = new File(destDir, base + "_" + counter + ext);
                        counter++;
                    }

                    boolean isCopy = rule.getAction() == SortingRule.Action.COPY;
                    boolean success = false;

                    try {
                        if (isCopy) {
                            java.nio.file.Files.copy(file.toPath(), destFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            success = true;
                        } else {
                            success = file.renameTo(destFile);
                            if (success) {
                                currentImages.remove(imgFile);
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("Rule execution failed for: " + file.getName() + " - " + e.getMessage());
                    }

                    if (success) {
                        count++;
                        break;
                    }
                }
            }
        }

        configService.saveConfig();
        showAlert("Rules Applied", "Successfully sorted " + count + " files according to active rules.");
        
        if (currentImages.isEmpty()) {
            imageView.setImage(null);
            clearVideo();
            currentImageIndex = -1;
        } else {
            if (currentImageIndex >= currentImages.size()) {
                currentImageIndex = currentImages.size() - 1;
            }
            displayCurrentImage();
        }
        updateHotkeyList();
        updateThumbnails();
    }

    private void sortCurrentImages() {
        if (currentImages == null || currentImages.isEmpty()) {
            return;
        }

        ImageFile currentFile = (currentImageIndex >= 0 && currentImageIndex < currentImages.size()) 
                ? currentImages.get(currentImageIndex) : null;

        String sortField = configService.getConfig().getSortField();
        String sortOrder = configService.getConfig().getSortOrder();
        boolean ascending = "Ascending".equals(sortOrder);

        currentImages.sort((a, b) -> ImageService.sortByField(a, b, sortField, ascending));

        if (currentFile != null) {
            currentImageIndex = currentImages.indexOf(currentFile);
            if (currentImageIndex == -1) {
                currentImageIndex = 0;
            }
        } else {
            currentImageIndex = 0;
        }

        displayCurrentImage();
        updateThumbnails();
    }
}
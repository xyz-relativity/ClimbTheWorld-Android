package com.climbtheworld.app.map.widget;

import static org.maplibre.android.style.layers.PropertyFactory.backgroundColor;
import static org.maplibre.android.style.layers.PropertyFactory.colorReliefColor;
import static org.maplibre.android.style.layers.PropertyFactory.fillColor;
import static org.maplibre.android.style.layers.PropertyFactory.fillOpacity;
import static org.maplibre.android.style.layers.PropertyFactory.hillshadeAccentColor;
import static org.maplibre.android.style.layers.PropertyFactory.hillshadeExaggeration;
import static org.maplibre.android.style.layers.PropertyFactory.hillshadeHighlightColor;
import static org.maplibre.android.style.layers.PropertyFactory.hillshadeIlluminationAltitude;
import static org.maplibre.android.style.layers.PropertyFactory.hillshadeIlluminationAnchor;
import static org.maplibre.android.style.layers.PropertyFactory.hillshadeMethod;
import static org.maplibre.android.style.layers.PropertyFactory.hillshadeShadowColor;
import static org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap;
import static org.maplibre.android.style.layers.PropertyFactory.iconAnchor;
import static org.maplibre.android.style.layers.PropertyFactory.iconIgnorePlacement;
import static org.maplibre.android.style.layers.PropertyFactory.iconImage;
import static org.maplibre.android.style.layers.PropertyFactory.iconOpacity;
import static org.maplibre.android.style.layers.PropertyFactory.iconPitchAlignment;
import static org.maplibre.android.style.layers.PropertyFactory.iconRotate;
import static org.maplibre.android.style.layers.PropertyFactory.iconRotationAlignment;
import static org.maplibre.android.style.layers.PropertyFactory.lineCap;
import static org.maplibre.android.style.layers.PropertyFactory.lineColor;
import static org.maplibre.android.style.layers.PropertyFactory.lineJoin;
import static org.maplibre.android.style.layers.PropertyFactory.lineOpacity;
import static org.maplibre.android.style.layers.PropertyFactory.lineWidth;
import static org.maplibre.android.style.layers.PropertyFactory.symbolZOrder;
import static org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap;
import static org.maplibre.android.style.layers.PropertyFactory.textColor;
import static org.maplibre.android.style.layers.PropertyFactory.textField;
import static org.maplibre.android.style.layers.PropertyFactory.textFont;
import static org.maplibre.android.style.layers.PropertyFactory.textHaloColor;
import static org.maplibre.android.style.layers.PropertyFactory.textHaloWidth;
import static org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement;
import static org.maplibre.android.style.layers.PropertyFactory.textOpacity;
import static org.maplibre.android.style.layers.PropertyFactory.textSize;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;

import com.climbtheworld.app.R;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.marker.MarkerUtils;
import com.climbtheworld.app.map.marker.NodeDisplayFilters;
import com.climbtheworld.app.map.marker.PoiMarkerDrawable;
import com.climbtheworld.app.map.marker.RouteStartPins;
import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.map.model.MapCameraState;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.model.MapZoomLevels;
import com.climbtheworld.app.map.style.ColorReliefShading;
import com.climbtheworld.app.map.style.MapStyleDefinition;
import com.climbtheworld.app.map.style.MapStyleRegistry;
import com.climbtheworld.app.map.style.ReliefLook;
import com.climbtheworld.app.map.style.SatelliteImagery;
import com.climbtheworld.app.map.style.SlopeShading;
import com.climbtheworld.app.map.style.TerrainShading;
import com.climbtheworld.app.map.widget.climbing.ClimbingGeometryBuilder;
import com.climbtheworld.app.map.widget.climbing.ClimbingRouteCounter;
import com.climbtheworld.app.map.widget.climbing.PinZoomWindows;
import com.climbtheworld.app.map.widget.climbing.RouteNumbers;
import com.climbtheworld.app.map.widget.climbing.RouteRelation;
import com.climbtheworld.app.map.widget.climbing.RouteStandIn;
import com.climbtheworld.app.map.widget.climbing.RouteStartPicks;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.navigate.widgets.CompassBlur;
import com.climbtheworld.app.navigate.widgets.CompassStatusBadge;
import com.climbtheworld.app.sensors.camera.VirtualCamera;
import com.climbtheworld.app.sensors.orientation.HeadingConfidence;
import com.climbtheworld.app.sensors.orientation.OrientationManager;
import com.climbtheworld.app.storage.CachedDataManager;
import com.climbtheworld.app.storage.TerrainElevation;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.logbook.Bookmarks;
import com.climbtheworld.app.storage.services.DownloadProgressListener;
import com.climbtheworld.app.storage.services.DownloadService;
import com.climbtheworld.app.utils.GeoUtils;
import com.climbtheworld.app.utils.Globals;
import com.climbtheworld.app.utils.Vector2d;
import com.climbtheworld.app.utils.Vector4d;
import com.climbtheworld.app.utils.constants.Constants;
import com.climbtheworld.app.utils.views.dialogs.ClusterDialogBuilder;
import com.climbtheworld.app.utils.views.dialogs.NodeDialogBuilder;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdate;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.constants.MapLibreConstants;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.gestures.MoveGestureDetector;
import org.maplibre.android.gestures.RotateGestureDetector;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.offline.OfflineManager;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.BackgroundLayer;
import org.maplibre.android.style.layers.ColorReliefLayer;
import org.maplibre.android.style.layers.FillLayer;
import org.maplibre.android.style.layers.HillshadeLayer;
import org.maplibre.android.style.layers.Layer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.RasterLayer;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonOptions;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.android.style.sources.RasterDemSource;
import org.maplibre.android.style.sources.RasterSource;
import org.maplibre.android.style.sources.TileSet;
import org.maplibre.android.style.terrain.Terrain;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

import needle.UiRelatedTask;

/**
 * MapLibre implementation for the primary map screen.
 */
public class MapLibreMapWidget {
	/**
	 * Washes out a button whose mode is off: GPS centering and the 3D terrain here, and ARCore's
	 * aiming tools button.
	 */
	public static final int BUTTON_OFF_TINT = Color.parseColor("#aaffffff");
	private static final double DEFAULT_ZOOM_LEVEL = 16;
	private static final double CENTER_ON_LOCATION_ZOOM_LEVEL = 24;
	private static final double POI_RENDER_MIN_ZOOM_LEVEL = MapZoomLevels.POI_AND_ROUTE_MIN;
	private static final int MAX_CACHED_POI_ICONS = 200;
	// The crag and area pins kept drawn, as MAX_CACHED_POI_ICONS: the style holds those on the
	// map, so this only spares drawing them again after the zoom or the view changed.
	private static final int MAX_CACHED_HULL_LABEL_ICONS = 300;
	// The most pixel bytes of the pin images given to the style in one call, see addImages.
	private static final long MAX_IMAGE_BATCH_BYTES = 4 * 1024 * 1024;
	// The pin images of the route tops, which those drawn alike share, see poiIconKey and
	// poiImageId.
	private static final String ROUTE_TOP_ICON_KEY = "route_top|";
	private static final float HULL_OUTLINE_WIDTH_DP = 1f;
	// The hull polygons, which the fill layer fills and the outline layer draws the rings of.
	private static final String HULL_SOURCE_ID = "ctw-hull-source";
	private static final String HULL_FILL_LAYER_ID = "ctw-hull-fill-layer";
	private static final String HULL_OUTLINE_LAYER_ID = "ctw-hull-outline-layer";
	private static final String WAY_SOURCE_ID = "ctw-way-source";
	private static final String WAY_CASING_LAYER_ID = "ctw-way-casing-layer";
	private static final String WAY_LAYER_ID = "ctw-way-layer";
	private static final float WAY_WIDTH_DP = 2f;
	private static final String VIEW_CONE_SOURCE_ID = "ctw-view-cone-source";
	private static final String VIEW_CONE_LAYER_ID = "ctw-view-cone-layer";
	private static final String VIEW_RANGE_SOURCE_ID = "ctw-view-range-source";
	private static final String VIEW_RANGE_LAYER_ID = "ctw-view-range-layer";
	private static final int VIEW_CONE_COLOR = 0xff2196f3;
	private static final float VIEW_CONE_FILL_OPACITY = 0.25f;
	private static final float VIEW_RANGE_LINE_OPACITY = 0.7f;
	private static final float VIEW_RANGE_LINE_WIDTH_DP = 1.5f;
	private static final int VIEW_CONE_ARC_SEGMENTS = 32;
	private static final int VIEW_RANGE_CIRCLE_SEGMENTS = 96;
	// How far the heading turns before the view cone and the observer arrow are drawn again, see
	// headingChanged.
	private static final double HEADING_EPSILON_DEGREES = 1;
	// How far the heading turns before a map following the compass turns with it. While the
	// device turns, each reading is further than this from the last, so the map turns with every
	// one of them, as smoothly as before: holding readings back by time made it choppy. This only
	// leaves out what a device lying still jitters by, which no one sees (at this angle, the
	// corner of the screen moves by about a pixel) but which kept the map drawing, saving its
	// camera and checking its data again, 50 times a second.
	private static final double CAMERA_BEARING_EPSILON_DEGREES = 0.05;
	private static final int FIT_RADIUS_PADDING_DP = 8;
	// Fraction of the visible span loaded beyond each edge of the view.
	private static final double LOAD_BOUNDS_PADDING = 0.25;
	private static final String POI_SOURCE_ID = "ctw-poi-source";
	private static final String POI_LAYER_ID = "ctw-poi-layer";
	private static final String OBSERVER_SOURCE_ID = "ctw-observer-source";
	private static final String OBSERVER_LAYER_ID = "ctw-observer-layer";
	private static final String HEADING_ACCURACY_LAYER_ID = "ctw-heading-accuracy-layer";
	private static final String HEADING_ACCURACY_IMAGE_PREFIX = "ctw-heading-accuracy-";
	private static final String HEADING_ACCURACY_IMAGE_PROPERTY = "headingAccuracyImage";
	// Also the beam over the arrow in the compass calibration, see CompassCalibrationView.
	public static final int HEADING_ACCURACY_COLOR = 0x802196f3;
	public static final float HEADING_ACCURACY_RADIUS_DP = 48f;
	// Wedges are only drawn for widths in whole steps, so that few images are made.
	private static final int HEADING_ACCURACY_STEP_DEGREES = 5;
	private static final String TAP_SOURCE_ID = "ctw-tap-source";
	private static final String TAP_LAYER_ID = "ctw-tap-layer";
	private static final String EDIT_SOURCE_ID = "ctw-edit-source";
	private static final String EDIT_LAYER_ID = "ctw-edit-layer";
	private static final String EDIT_IMAGE_ID = "ctw-edit-image";
	private static final String CLUSTER_SOURCE_ID = "ctw-cluster-source";
	private static final String CLUSTER_LAYER_ID = "ctw-cluster-layer";
	private static final String CLUSTER_IMAGE_ID = "ctw-cluster-image";
	// With the filter badge, while the clusters count only the POIs matching the display filters.
	private static final String CLUSTER_FILTERED_IMAGE_ID = "ctw-cluster-filtered-image";
	static final String TERRAIN_SOURCE_ID = "ctw-terrain-source";
	private static final String SHADING_LAYER_ID = "ctw-shading-layer";
	// Under the slope colours or the colour relief, see MapStyleDefinition.Ground.
	private static final String GROUND_LAYER_ID = "ctw-ground-layer";
	// One for each band of slopes, followed by its index in SlopeShading.BANDS.
	private static final String SLOPE_LAYER_ID = "ctw-slope-layer";
	private static final String COLOR_RELIEF_LAYER_ID = "ctw-color-relief-layer";
	private static final String IMAGERY_SOURCE_ID = "ctw-imagery-source";
	private static final String IMAGERY_LAYER_ID = "ctw-imagery-layer";
	private static final String CLUSTER_COUNT_PROPERTY = "point_count";
	private static final float CLUSTER_TEXT_SIZE_SP = 14f;
	private static final String ICON_PROPERTY = "icon";
	private static final String POI_ID_PROPERTY = "poiId";
	private static final String ROTATION_PROPERTY = "rotation";
	private static final String OBSERVER_IMAGE_ID = "ctw-observer-image";
	private static final String OBSERVER_NO_HEADING_IMAGE_ID = "ctw-observer-no-heading-image";
	private static final String TAP_IMAGE_ID = "ctw-tap-image";
	private static final String EMPTY_FEATURE_COLLECTION =
			"{\"type\":\"FeatureCollection\",\"features\":[]}";
	private static final float MANUAL_ROTATION_DEADBAND_DEGREES = 12f;
	// The zoom levels at which more is loaded for the view: the routes are numbered from CRAG_MIN,
	// see invalidateData. Crossing one needs the database again, see refreshForView.
	private static final List<Float> RELOAD_ZOOM_LEVELS =
			Collections.singletonList(MapZoomLevels.CRAG_MIN);
	// How far the view zooms in past the zoom its data was loaded at before the data is loaded
	// again, for the smaller view: see isZoomedInPastLoad.
	static final double RELOAD_ZOOM_IN_LEVELS = 2;
	// The tag of what applyCacheSize logs.
	private static final String CACHE_TAG = "MapCache";
	// The size MapLibre's tile cache was last given, in megabytes, see applyCacheSize.
	private static int appliedCacheSizeMb;
	private static final Map<Profile, SessionState> sessionStates = new EnumMap<>(Profile.class);
	private final AppCompatActivity parent;
	// The map and its buttons. Buttons are only looked up in it, as an activity may have more
	// than one map, such as the node editor's and its A.R. placement's minimap.
	private final View container;
	private final Configs configs;
	private final SessionState session;
	// See Profile.styleKey.
	private final Configs.ConfigKey styleKey;
	private final MapView mapView;
	private final View loadingIndicator;
	private final MapLoadingMessage loadingMessage;
	private final ClimbingGeometryBuilder climbingGeometryBuilder = new ClimbingGeometryBuilder();
	private final Map<Long, DisplayableGeoNode> visiblePois = new ConcurrentHashMap<>();
	private final Map<Long, DisplayableGeoNode> renderedPois = new HashMap<>();
	private final Map<String, ClimbingGeometryBuilder.GeometrySpec> renderedHullLabels =
			new HashMap<>();
	// The pins drawn, by what they are drawn from (see poiIconKey), the least recently used
	// dropped first. Only touched on the map executor's thread, see preparePoiFeature.
	private final Map<String, Bitmap> poiBitmaps = lruCache(MAX_CACHED_POI_ICONS);
	// The images in the style, pruned of what the sources no longer use once they are set, see
	// publishPoiFeatures.
	private final Set<String> registeredPoiImages = new HashSet<>();
	private final Set<String> registeredHeadingAccuracyImages = new HashSet<>();
	// Also read where the label pins are drawn, off the UI thread, see prepareClimbingGeometry.
	private final Set<String> registeredHullLabelImages = ConcurrentHashMap.newKeySet();
	// The label pins drawn, by image ID, the least recently used dropped first. Only touched on
	// the map executor's thread, see prepareClimbingGeometry.
	private final Map<String, Bitmap> hullLabelBitmaps = lruCache(MAX_CACHED_HULL_LABEL_ICONS);
	// The label images the rendered hull label features use, see registerHullLabelImages.
	private Set<String> renderedHullLabelImages = Collections.emptySet();
	private final boolean forceGhostPois;
	private final boolean showTapMarker;
	// See Profile.terrainKey, tilt3dKey and tilt2dKey: the tilt keys are null for a map that
	// keeps no tilt.
	private final Configs.ConfigKey terrainKey;
	private final Configs.ConfigKey tilt3dKey;
	private final Configs.ConfigKey tilt2dKey;
	// Whether the map stands on the 3D terrain, as terrainKey said last, see applyTerrain3d.
	private boolean terrain3d;
	// Colours the ground by its slope and outlines its cliffs, null for a map that never does, see
	// Profile.slopeOverlay.
	private final SlopeOverlay slopeOverlay;
	private List<ClimbingGeometryBuilder.GeometrySpec> pendingClimbingGeometry =
			Collections.emptyList();
	private String pendingHullGeoJson = EMPTY_FEATURE_COLLECTION;
	// The features of the pins of the crag and area relations showing them, which go on the map
	// with the other pins prepared for the same zoom, see publishPoiFeatures, so that one never
	// shows along with those of what it holds.
	private List<String> pendingHullLabelFeatures = Collections.emptyList();
	private List<String> renderedHullLabelFeatures = Collections.emptyList();
	// The crag and area relations whose pins the prepared geometry shows, see hullLabelsToShow,
	// and their pins the style lacked, drawn.
	private List<ClimbingGeometryBuilder.GeometrySpec> pendingHullLabels =
			Collections.emptyList();
	private Map<String, Bitmap> pendingHullLabelBitmaps = Collections.emptyMap();
	private String pendingWayGeoJson = EMPTY_FEATURE_COLLECTION;
	private String pendingClusterGeoJson = EMPTY_FEATURE_COLLECTION;
	// The POIs in the cluster source, by the marker id each cluster leaf carries.
	private Map<Long, DisplayableGeoNode> pendingClusterPois = Collections.emptyMap();
	// Whether the clusters count only the POIs matching the display filters, and wear the filter
	// badge for it.
	private boolean pendingClusterFiltered;
	private Map<Long, DisplayableGeoNode> renderedClusterPois = Collections.emptyMap();
	// The zoom the climbing geometry is prepared for, see prepareClimbingGeometry.
	private double pendingClimbingZoom;
	// The zoom levels at which what is drawn of the loaded data changes, see refreshForView.
	private Set<Float> displayZoomLevels = Collections.emptySet();
	// The route relations loaded, by the IDs of their pitches, see isRouteGhost.
	private Map<Long, RouteRelation> loadedPitchRoutes = Collections.emptyMap();
	// The pins of the routes starting at a node of no pin of its own, by that node, see
	// isOtherRouteOfStart.
	private volatile Map<Long, RouteWay.Start> loadedStarts = Collections.emptyMap();
	// How many times a pin of a start stepped, and how many times it had when the lines of the
	// routes were prepared, off the UI thread: they are drawn again once it stepped since, see
	// onDataPrepared.
	private volatile int startSteps;
	private volatile int preparedStartSteps;
	// The zoom from which the pin of each loaded POI shows, by marker ID, for those showing
	// before POI_RENDER_MIN_ZOOM_LEVEL or after: the nodes of a crag or area show from where it
	// hands over to them, see PinZoomWindows and poiMinZooms.
	private volatile Map<Long, Float> loadedPoiMinZooms = Collections.emptyMap();
	// The numbers of the routes in their crags as of the last load, which the pins of a start
	// show each, see preparePoiFeature.
	private volatile RouteNumbers loadedRouteNumbers = RouteNumbers.NONE;
	private MapLibreMap map;
	private UiRelatedTask<Boolean> updateTask;
	private int markerRenderGeneration;
	// Draws the pins off the UI thread, see renderMarkers.
	private UiRelatedTask<PreparedPins> markerTask;
	// Draws the lines of the routes anew once a pin of a start stepped, see redrawRouteWays.
	private UiRelatedTask<String> routeWayTask;
	// Made up until the first real position, see isObserverKnown.
	private MapCoordinate observerLocation;
	private MapCoordinate tapLocation;
	// Unknown until the first heading arrives, and for good on devices without a compass.
	private double lastSensorHeadingDegrees = Double.NaN;
	// How far off that heading may be, NaN when the device does not tell.
	private double lastHeadingAccuracyDegrees = Double.NaN;
	// Null in containers whose compass button has no badge.
	private CompassStatusBadge compassStatusBadge;
	private CompassAccuracyArcDrawable compassAccuracyArc;
	// Blurs the compass button's needle while the heading is not to be trusted, as each
	// orientation reading tells, see onOrientationChange and CompassBlur.
	private CompassBlur compassBlur;
	private double viewConeFieldOfViewDegrees;
	private double viewConeRangeMeters;
	private double initialFitRadiusMeters;
	private boolean initialFitPending;
	private boolean initialFitWaitingForLayout;
	// The bounds centerOnBounds is to fit once the map can, null for none.
	private BoundsFit pendingFit;
	private boolean pendingFitWaitingForLayout;
	private MapCoordinate renderedViewConeCenter;
	private double renderedViewConeHeadingDegrees = Double.NaN;
	private double renderedViewConeFieldOfViewDegrees;
	private double renderedViewConeRangeMeters;
	// What the observer marker shows, so that it is only sent again once it would look
	// different, see updateObserverMarker. Null, NaN and null before it is first drawn.
	private MapCoordinate renderedObserverLocation;
	private double renderedObserverHeadingDegrees = Double.NaN;
	private String renderedObserverAccuracyImage;
	// What is being edited, drawn solid above the other pins at every zoom, which the editors
	// fade out, see setEditMarkers.
	private List<DisplayableGeoNode> editMarkerPois = new ArrayList<>();
	private int editMarkerImageCount = 0;
	// The collections among the edit markers, by ClimbingGeometryBuilder.collectionKey: their
	// hulls and lines keep their colours. Read where those are drawn, off the UI thread, see
	// prepareClimbingGeometry, and those they were last drawn with.
	private volatile Set<String> editedCollections = Collections.emptySet();
	private volatile Set<String> preparedEditedCollections = Collections.emptySet();
	// The loaded hulls of the crags and areas, by ClimbingGeometryBuilder.collectionKey, where
	// the edit markers of crags and areas go, in the editors, see editMarkerLocation: as loaded,
	// off the UI thread, and as drawn.
	private volatile Map<String, ClimbingGeometryBuilder.GeometrySpec> loadedHulls =
			Collections.emptyMap();
	private Map<String, ClimbingGeometryBuilder.GeometrySpec> drawnHulls = Collections.emptyMap();
	private OnMapClickListener onMapClickListener;
	private OnPoiClickListener onPoiClickListener;
	private OnCollectionClickListener onCollectionClickListener;
	private OnFollowCompassChangeListener onFollowCompassChangeListener;
	private boolean followObserver;
	// The style shown, or loading, null before the first.
	private String loadedStyleId;
	// The area and zoom the data is loaded for, or being loaded for, see invalidateData.
	private MapBounds loadedBounds;
	private double loadedZoom;
	// Whether the data for loadedBounds is loaded and drawn, so a zoom can be drawn from it.
	private boolean dataLoaded;
	// Whether a task loads the data for the view, or prepares the loaded data for a zoom.
	private boolean dataTaskRunning;
	private boolean styleLoaded;
	// Set by onDestroy, which also leaves the widget without a map or a style, as it was before
	// its map was ready: whatever reaches it late (a posted fit, a sensor reading, a call from
	// the activity) then finds nothing to draw on. Checked only where that is not enough: where
	// the map or its style would be set again, where a listener has the map it was added to, and
	// where a place asked for without a map is kept for the map to open on.
	private boolean destroyed;
	// Loads the data for the view again once a download wrote a country, which a move within
	// the bounds loaded would not, see refreshForView.
	private final DownloadProgressListener downloads =
			DownloadProgressListener.onEachDone(this::onDownloaded);
	// Draws the bookmarks anew once they changed, see onBookmarksChanged.
	private final Runnable bookmarksChanged = this::onBookmarksChanged;
	// Draws the pins and the lines of the routes anew once one of a start stepped to another
	// route, here or in another view, see RouteStartPicks.
	private final Runnable startPicked = this::onStartPicked;
	private MapLibreMap.CancelableCallback buttonAnimation;
	private RotationMode rotationMode;

	public MapLibreMapWidget(AppCompatActivity parent, View container, Bundle savedInstanceState) {
		this(parent, container, savedInstanceState, Profile.DEFAULT);
	}

	public MapLibreMapWidget(AppCompatActivity parent, View container, Bundle savedInstanceState,
	                         Profile profile) {
		this(parent, container, savedInstanceState, profile, false, true);
	}

	public MapLibreMapWidget(AppCompatActivity parent, View container, Bundle savedInstanceState,
	                         Profile profile, boolean forceGhostPois, boolean showTapMarker) {
		this.parent = parent;
		this.container = container;
		this.configs = Configs.instance(parent);
		this.session = sessionStates.computeIfAbsent(profile, SessionState::new);
		this.followObserver = session.followObserver;
		this.rotationMode = session.rotationMode;
		this.forceGhostPois = forceGhostPois;
		this.showTapMarker = showTapMarker;
		this.slopeOverlay = profile.slopeOverlay ? new SlopeOverlay(parent) : null;
		this.styleKey = profile.styleKey;
		this.terrainKey = profile.terrainKey;
		this.tilt3dKey = profile.tilt3dKey;
		this.tilt2dKey = profile.tilt2dKey;
		this.terrain3d = configs.getBoolean(terrainKey);
		this.mapView = container.findViewById(R.id.openMapView);
		this.loadingIndicator = container.findViewById(R.id.mapLoadingIndicator);
		this.loadingMessage = new MapLoadingMessage(mapView);
		this.observerLocation = new MapCoordinate(Globals.virtualCamera.decimalLatitude,
				Globals.virtualCamera.decimalLongitude, Globals.virtualCamera.elevationMeters);
		this.tapLocation = observerLocation;

		applyCacheSize(parent);
		MapDataConnection.apply(parent);
		mapView.onCreate(savedInstanceState);
		loadingMessage.showSoon();
		configureControls(container);
		mapView.getMapAsync(this::onMapReady);
		DownloadService.addListener(downloads);
		Bookmarks.addListener(parent, bookmarksChanged);
		RouteStartPicks.shared().addListener(startPicked);
	}

	private void onDownloaded() {
		invalidateData();
		// The download may have changed what a bookmarked crag holds.
		Bookmarks.changed(parent);
	}

	/**
	 * While only the bookmarked show, draws them anew after a bookmark was set or cleared, or
	 * they were first loaded.
	 */
	private void onBookmarksChanged() {
		if (configs.getBoolean(Configs.ConfigKey.filterBookmarked)) {
			invalidateData();
		}
	}

	/**
	 * Gives MapLibre's tile cache, which all the maps share, the size of the settings,
	 * Configs.ConfigKey.mapCacheSizeMb: as the app starts, see MainActivity, as the first map
	 * opens should the app have started elsewhere, and as the user leaves the settings after
	 * changing it. A smaller size drops the tiles seen the longest ago at once. Only to be used
	 * from the main thread.
	 * <p>
	 * MapLibre only keeps the size while the app runs, so it is told each time the app starts.
	 * The first time, it works out how much the cache holds by reading through the whole cache
	 * file (maplibre-native 13.8, OfflineDatabase::initAmbientCacheSize), seconds for a full
	 * one, and the longer the larger the cache, on the one thread that also reads the style and
	 * the tiles from the cache: a map opened meanwhile stays blank, and says it is loading, see
	 * MapLoadingMessage. So MapLibre is told as early as the app can, for the reading to be
	 * done, or well on its way, by the time the first map opens. Not telling MapLibre does not
	 * spare it: MapLibre then reads the cache the same way as it stores its first tile. Telling
	 * it only once the first map had opened was tried: what the user asked for by then, as on
	 * zooming out at once, waited instead, a map with parts missing that looked broken.
	 */
	public static synchronized void applyCacheSize(Context context) {
		final int sizeMb = Configs.instance(context).getInt(Configs.ConfigKey.mapCacheSizeMb);
		if (sizeMb == appliedCacheSizeMb) {
			return;
		}
		Context application = context.getApplicationContext();
		MapLibre.getInstance(application);
		final long started = SystemClock.elapsedRealtime();
		OfflineManager.getInstance(application).setMaximumAmbientCacheSize(
				MapCacheSize.bytes(sizeMb), new OfflineManager.FileSourceCallback() {
					@Override
					public void onSuccess() {
						// The first time of a run, how long MapLibre took to read through its
						// cache, during which it reads nothing else from it.
						Log.i(CACHE_TAG, "Cache size of " + sizeMb + " MB set in "
								+ (SystemClock.elapsedRealtime() - started) + " ms");
					}

					@Override
					public void onError(@NonNull String message) {
						Log.w(CACHE_TAG, "Cache size of " + sizeMb + " MB not set: " + message);
					}
				});
		appliedCacheSizeMb = sizeMb;
	}

	private static LatLng toLatLng(MapCoordinate coordinate) {
		return new LatLng(coordinate.getLatitude(), coordinate.getLongitude(),
				coordinate.getAltitudeMeters());
	}

	private static MapCoordinate fromLatLng(LatLng coordinate) {
		return new MapCoordinate(coordinate.getLatitude(), coordinate.getLongitude(),
				coordinate.getAltitude());
	}

	static boolean isPoiVisibleAtZoom(GeoNode poi, double zoom) {
		return isPoiVisibleAtZoom(poi, zoom, null);
	}

	/**
	 * @param minZoom the zoom from which the pin of the POI shows, see poiMinZooms; null for one
	 *                showing from POI_RENDER_MIN_ZOOM_LEVEL, as the nodes in no crag or area
	 */
	static boolean isPoiVisibleAtZoom(GeoNode poi, double zoom, Float minZoom) {
		return zoom >= (minZoom != null ? minZoom : POI_RENDER_MIN_ZOOM_LEVEL)
				|| (zoom >= MapZoomLevels.AREA_MIN
				&& poi.getNodeType() == OsmEntity.EntityClimbingType.artificial);
	}

	/**
	 * The zoom from which the pin of each POI shows, by marker ID, for those of the nodes of a
	 * crag or area, which show from where it hands over to them. A route mapped as a way shows
	 * whole, its line, its bottom and its top alike, from where its line does, see
	 * PinZoomWindows.Result.wayZoom: its top goes with it, as a crag often lists only where the
	 * route starts. A route relation shows its start, its top and the anchors between its
	 * pitches with the last of its pitches. A top several routes end at shows with the first of
	 * them to show, and so does a start several routes start at.
	 *
	 * @param pitchRoutes the route relations by the IDs of their pitches
	 */
	static Map<Long, Float> poiMinZooms(Collection<DisplayableGeoNode> pois,
	                                    PinZoomWindows.Result zooms,
	                                    List<ClimbingGeometryBuilder.GeometrySpec> geometries,
	                                    Map<Long, RouteRelation> pitchRoutes) {
		Map<Long, Float> result = new HashMap<>();
		for (DisplayableGeoNode poi : pois) {
			if (isNode(poi.geoNode)) {
				float zoom = zooms.nodeZoom(poi.geoNode.osmID);
				if (zoom != POI_RENDER_MIN_ZOOM_LEVEL) {
					result.put(markerId(poi.geoNode), zoom);
				}
			}
		}
		// Where the pins of the nodes show, which the ends of a route relation show no sooner
		// than.
		Map<Long, Float> nodeZooms = new HashMap<>(result);
		// The zoom of each route relation, by the marker ID of its start.
		Map<Long, Float> relationZooms = new HashMap<>();
		Map<Long, RouteRelation> relations = new HashMap<>();
		// The anchors between the pitches of each route relation, see addPitchAnchors, by the
		// marker ID of its start.
		Map<Long, Set<Long>> relationAnchors = new HashMap<>();
		// The zoom of each top, of the routes it is the pin of, see addRouteWay, and of each
		// start, of the routes starting there.
		Map<Long, Float> topZooms = new HashMap<>();
		Map<Long, Float> startZooms = new HashMap<>();
		for (ClimbingGeometryBuilder.GeometrySpec geometry : geometries) {
			if (geometry.route == null) {
				continue;
			}
			RouteRelation routeRelation = pitchRoutes.get(geometry.collection.osmID);
			if (routeRelation != null) {
				long startId = markerId(routeRelation.start);
				relationZooms.merge(startId, geometry.minZoom, Math::max);
				relations.put(startId, routeRelation);
				if (routeRelation.startsAtAnchor(geometry.route)) {
					relationAnchors.computeIfAbsent(startId, start -> new HashSet<>())
							.add(markerId(geometry.route.bottom));
				}
			} else if (geometry.route.start != null) {
				// The start of the routes at its bottom, see addRouteWay.
				startZooms.merge(markerId(geometry.route.bottom), geometry.minZoom, Math::min);
				topZooms.merge(markerId(geometry.route.top), geometry.minZoom, Math::min);
			} else {
				// Its bottom, with a pin of its own.
				result.put(markerId(geometry.route.bottom), geometry.minZoom);
				topZooms.merge(markerId(geometry.route.top), geometry.minZoom, Math::min);
			}
		}
		for (Map.Entry<Long, Float> relationZoom : relationZooms.entrySet()) {
			result.merge(relationZoom.getKey(), relationZoom.getValue(), Math::max);
			Set<Long> anchorIds = new HashSet<>(relationAnchors.getOrDefault(
					relationZoom.getKey(), Collections.emptySet()));
			anchorIds.add(markerId(relations.get(relationZoom.getKey()).top));
			for (long topId : anchorIds) {
				topZooms.merge(topId, Math.max(relationZoom.getValue(),
						nodeZooms.getOrDefault(topId, relationZoom.getValue())), Math::min);
			}
		}
		result.putAll(startZooms);
		result.putAll(topZooms);
		return result;
	}

	private static long markerId(GeoNode poi) {
		return isNode(poi) ? poi.osmID : -poi.osmID;
	}

	private static boolean isNode(GeoNode poi) {
		return "node".equals(poi.jsonNodeInfo.optString("type"));
	}

	private void onMapReady(MapLibreMap map) {
		if (destroyed) {
			return;
		}
		this.map = map;
		// On the 3D terrain, the place the camera is moved to stays in the middle of the screen,
		// on the ground: MapLibre otherwise leaves the centre at the height it had, sea level
		// until a gesture, so a tilted map looks at the slope in front of that place, by the
		// height of the ground times the tangent of the tilt. The moves made here give no height:
		// following the observer, turning with the compass, centring on an element. Nothing
		// changes for a map off the terrain.
		map.setCenterClampedToGround(true);
		map.getUiSettings().setCompassEnabled(false);
		map.getUiSettings().setLogoEnabled(false);
		map.getUiSettings().setAttributionGravity(Gravity.BOTTOM | Gravity.START);
		int attributionMargin = Globals.convertDpToPixel(8).intValue();
		map.getUiSettings()
				.setAttributionMargins(attributionMargin, attributionMargin, attributionMargin,
						attributionMargin);
		map.getGesturesManager().getRotateGestureDetector()
				.setAngleThreshold(MANUAL_ROTATION_DEADBAND_DEGREES);
		map.addOnMapClickListener(point -> {
			// A tap is only told once it cannot be a double tap, which can be after the screen
			// closed.
			if (destroyed) {
				return false;
			}
			PointF screenPoint = map.getProjection().toScreenLocation(point);
			if (onClusterClick(screenPoint)) {
				return true;
			}
			List<Feature> features = map.queryRenderedFeatures(screenPoint, POI_LAYER_ID);
			if (!features.isEmpty() && features.get(0).hasProperty(POI_ID_PROPERTY)) {
				long poiId = features.get(0).getNumberProperty(POI_ID_PROPERTY).longValue();
				DisplayableGeoNode poi = renderedPois.get(poiId);
				// The top of a route, and the start of a route relation or of a route way whose
				// bottom has no pin of its own, leave the details to the route, as in the AR
				// view. The pin of the routes starting at such a bottom shows one of them, with
				// arrows beside its head to step to the others and a band of them all around it,
				// see RouteStartPins: a tap beside the head steps, one on the band lists them,
				// any other opens the route shown, faded out by the display filters or not, as
				// any pin. The top of several routes lists them, see
				// NodeDialogBuilder.showNodeInfoDialog; an editor, which takes the taps to add
				// what is tapped, cannot tell which of them is meant, and has no use for a
				// pitch of a route relation, which the anchor it starts from opens.
				if (poi != null && poi.geoNode instanceof RouteWay.Start) {
					RouteWay.Start start = (RouteWay.Start) poi.geoNode;
					NodeDisplayFilters.Settings filters = displayFilters();
					Predicate<GeoNode> steppable = route -> !isGhost(route, filters);
					RouteStartPicks.Shown shown = RouteStartPicks.shared().shown(start, steppable);
					PointF node = map.getProjection().toScreenLocation(
							new LatLng(start.decimalLatitude, start.decimalLongitude));
					RouteStartPins.Tap tap = RouteStartPins.tapAt(screenPoint.x - node.x,
							node.y - screenPoint.y, shown);
					if (RouteStartPicks.shared().step(start, steppable, tap.direction())) {
						return true;
					}
					if (tap == RouteStartPins.Tap.LIST) {
						if (onPoiClickListener != null) {
							return true;
						}
						poi = new DisplayableGeoNode(start, !isGhost(start, filters));
					} else {
						GeoNode route = start.routes.get(shown.index());
						poi = new DisplayableGeoNode(route, !isGhost(route, filters));
					}
				} else if (poi != null && poi.geoNode instanceof RouteStandIn) {
					List<GeoNode> routes = ((RouteStandIn) poi.geoNode).routes;
					if (routes.size() == 1 && !(routes.get(0) instanceof RouteRelation.Pitch)) {
						poi = new DisplayableGeoNode(routes.get(0), poi.isShowPoiInfoDialog());
					} else if (onPoiClickListener != null) {
						return true;
					}
				}
				if (poi != null && onPoiClickListener != null) {
					onPoiClickListener.onPoiClick(poi);
					return true;
				}
				if (poi != null && poi.isShowPoiInfoDialog()) {
					poi.showOnClickDialog(parent);
					return true;
				}
			}

			if (!features.isEmpty()
					&& features.get(0).hasProperty(ClimbingGeometryBuilder.LABEL_KEY_PROPERTY)) {
				String labelKey = features.get(0).getStringProperty(
						ClimbingGeometryBuilder.LABEL_KEY_PROPERTY);
				ClimbingGeometryBuilder.GeometrySpec geometry = renderedHullLabels.get(labelKey);
				if (geometry != null && geometry.collection != null
						&& onCollectionClickListener != null) {
					onCollectionClickListener.onCollectionClick(geometry.collection);
					return true;
				}
				// A crag or area the display filters leave no route of opens nothing, as a pin
				// they leave out, nor does one the editors fade out, as their other pins.
				if (geometry != null && geometry.collection != null
						&& geometry.labelCoordinate != null && !forceGhostPois
						&& !geometry.isFilteredOut()) {
					NodeDialogBuilder.showCollectionInfoDialog(parent, geometry.collection,
							geometry.labelCoordinate);
					return true;
				}
			}

			if (onMapClickListener != null) {
				onMapClickListener.onMapClick(fromLatLng(point));
				setFollowObserver(false);
				return true;
			}

			tapLocation = fromLatLng(point);
			setFollowObserver(false);
			updateTapMarker();
			return true;
		});
		map.addOnMoveListener(new MapLibreMap.OnMoveListener() {
			@Override
			public void onMoveBegin(@NonNull MoveGestureDetector detector) {
				setFollowObserver(false);
			}

			@Override
			public void onMove(@NonNull MoveGestureDetector detector) {
			}

			@Override
			public void onMoveEnd(@NonNull MoveGestureDetector detector) {
			}
		});
		map.addOnRotateListener(new MapLibreMap.OnRotateListener() {
			@Override
			public void onRotateBegin(@NonNull RotateGestureDetector detector) {
				if (rotationMode != RotationMode.USER) {
					setRotationMode(RotationMode.USER);
				}
			}

			@Override
			public void onRotate(@NonNull RotateGestureDetector detector) {
				updateCompassButton();
			}

			@Override
			public void onRotateEnd(@NonNull RotateGestureDetector detector) {
				updateCompassButton();
			}
		});
		// While the user turns the map, the compass button turns with it, as the rotate buttons
		// turn it too.
		map.addOnCameraMoveListener(() -> {
			if (rotationMode != RotationMode.USER) {
				return;
			}
			ImageView compassButton = container.findViewById(R.id.compassButton);
			if (compassButton != null) {
				compassButton.setRotation(-(float) map.getCameraPosition().bearing);
			}
		});
		map.addOnCameraIdleListener(() -> {
			if (!styleLoaded) {
				return;
			}
			saveCamera();
			refreshForView();
		});
		loadSelectedStyle();
	}

	private void configureControls(View container) {
		View layerButton = container.findViewById(R.id.mapLayerToggleButton);
		if (layerButton != null) {
			layerButton.setOnClickListener(view -> selectNextStyle());
		}

		ImageView locationButton = container.findViewById(R.id.mapCenterOnGpsButton);
		if (locationButton != null) {
			locationButton.setOnClickListener(view -> setFollowObserver(true));
		}

		View zoomInButton = container.findViewById(R.id.mapZoomInButton);
		if (zoomInButton != null) {
			zoomInButton.setOnClickListener(
					view -> animateFromButton(CameraUpdateFactory.zoomIn()));
		}

		View zoomOutButton = container.findViewById(R.id.mapZoomOutButton);
		if (zoomOutButton != null) {
			zoomOutButton.setOnClickListener(
					view -> animateFromButton(CameraUpdateFactory.zoomOut()));
		}

		// The 3D button between the zoom buttons turns the 3D terrain on and off, and shows which.
		View terrain3dButton = container.findViewById(R.id.map3dButton);
		if (terrain3dButton != null) {
			terrain3dButton.setOnClickListener(view -> setTerrain3d(!terrain3d));
		}
		update3dButton();

		View tiltButton = container.findViewById(R.id.mapTiltButton);
		if (tiltButton != null) {
			tiltButton.setOnClickListener(view -> toggleTiltFromButton());
		}

		View slopeOverlayButton = container.findViewById(R.id.mapSlopeOverlayButton);
		if (slopeOverlayButton != null) {
			slopeOverlayButton.setOnClickListener(view -> toggleSlopeOverlayFromButton());
		}

		ImageView compassButton = container.findViewById(R.id.compassButton);
		if (compassButton != null) {
			compassButton.setOnClickListener(view -> {
				setRotationMode(RotationMode.values()[(rotationMode.ordinal() + 1) %
						RotationMode.values().length]);
			});
			compassAccuracyArc = new CompassAccuracyArcDrawable();
			compassButton.setForeground(compassAccuracyArc);
			compassBlur = new CompassBlur(compassButton);
		}

		ImageView badge = container.findViewById(R.id.compassStatusBadge);
		if (badge != null) {
			compassStatusBadge = new CompassStatusBadge(badge);
		}

		updateLocationButton();
		updateCompassButton();
		applySlopeOverlaySetting();
	}

	private void loadSelectedStyle() {
		if (map == null) {
			return;
		}
		if (slopeOverlay != null) {
			slopeOverlay.onStyleGone();
		}

		MapStyleDefinition style = getSelectedStyle();
		loadedStyleId = style.getId();
		applyMinZoom(style);
		loadingMessage.showSoon();
		map.setStyle(style.getStyleUrl(), loadedStyle -> {
			if (destroyed) {
				return;
			}
			loadingMessage.hide();
			styleLoaded = true;
			registeredPoiImages.clear();
			registeredHeadingAccuracyImages.clear();
			registeredHullLabelImages.clear();
			renderedHullLabelImages = Collections.emptySet();
			renderedPois.clear();
			renderedHullLabels.clear();
			renderedHullLabelFeatures = Collections.emptyList();
			renderedViewConeCenter = null;
			renderedViewConeHeadingDegrees = Double.NaN;
			renderedObserverLocation = null;
			renderedObserverHeadingDegrees = Double.NaN;
			renderedObserverAccuracyImage = null;
			switch (style.getGround()) {
				case SLOPES:
					addSlopeColours(loadedStyle, style.getGroundBelowLayerId(),
							style.getShadingBelowLayerId());
					break;
				case COLOR_RELIEF:
					addColorRelief(loadedStyle, style.getGroundBelowLayerId(),
							style.getShadingBelowLayerId());
					break;
				case SATELLITE:
					addSatelliteImagery(loadedStyle, style.getGroundBelowLayerId());
					break;
				default:
					break;
			}
			if (style.hasTerrainShading()) {
				addTerrainShading(loadedStyle, style.getShadingBelowLayerId(),
						style.getGround().getRelief());
			}
			// Whatever the style, the terrain tiles are there for the 3D terrain to be turned on.
			addTerrainSource(loadedStyle);
			if (terrain3d) {
				loadedStyle.setTerrain(newTerrain3d());
			}
			initializeOverlayLayers(loadedStyle);
			if (slopeOverlay != null) {
				slopeOverlay.onStyleLoaded(loadedStyle, style, HULL_FILL_LAYER_ID);
			}
			applyCamera(session.camera != null ? session.camera
					: new MapCameraState(observerLocation, DEFAULT_ZOOM_LEVEL, 0, openingTilt()),
					false);
			applyInitialFit();
			applyPendingFit();
			applyRotationMode();
			renderMarkers();
			invalidateData();
			updateSlopeOverlay();
		});
	}

	/**
	 * Shades the relief into the base map, see {@link TerrainShading}: under the given layer of
	 * the base map, so that what is drawn from it on stays clear. Should the base map no longer
	 * have that layer, under its first labels.
	 *
	 * @param relief how to shade it over the ground of the style
	 */
	private static void addTerrainShading(Style style, String belowLayerId, ReliefLook relief) {
		addTerrainSource(style);
		HillshadeLayer shading = new HillshadeLayer(SHADING_LAYER_ID, TERRAIN_SOURCE_ID)
				.withProperties(
						// As Mapterhorn advises for its tiles, the finest of which are very
						// detailed.
						hillshadeMethod(Property.HILLSHADE_METHOD_IGOR),
						hillshadeIlluminationAnchor(relief.litFromTheMap
								? Property.HILLSHADE_ILLUMINATION_ANCHOR_MAP
								: Property.HILLSHADE_ILLUMINATION_ANCHOR_VIEWPORT),
						hillshadeExaggeration(Expression.interpolate(Expression.linear(),
								Expression.zoom(),
								Expression.stop(TerrainShading.WORLD_ZOOM,
										relief.worldExaggeration),
								Expression.stop(TerrainShading.REGION_ZOOM,
										relief.regionExaggeration))),
						hillshadeShadowColor(new String[]{relief.shadowColor}),
						hillshadeHighlightColor(new String[]{relief.highlightColor}),
						hillshadeAccentColor(relief.accentColor));
		addLayerBelow(style, shading, belowLayerId);
	}

	/**
	 * Colours the ground of the base map by slope, see {@link SlopeShading}: a ground of the
	 * colour of the cliffs, which covers the layers of the base map under it, and over it a layer
	 * for each band of slopes, the flatter over the steeper. All go under the first of the given
	 * layers of the base map it has, or else under its first labels.
	 */
	private static void addSlopeColours(Style style, String... belowLayerIds) {
		addTerrainSource(style);
		BackgroundLayer ground = new BackgroundLayer(GROUND_LAYER_ID)
				.withProperties(backgroundColor(SlopeShading.GROUND_COLOR));
		addLayerBelow(style, ground, belowLayerIds);
		// Each goes over the ones added before it, so the steepest first.
		List<SlopeShading.Band> bands = SlopeShading.BANDS;
		for (int i = bands.size() - 1; i >= 0; i--) {
			SlopeShading.Band band = bands.get(i);
			// Lit from straight above, it shades the ground by its slope alone, whichever way it
			// faces.
			HillshadeLayer layer = new HillshadeLayer(SLOPE_LAYER_ID + "-" + i, TERRAIN_SOURCE_ID)
					.withProperties(
							hillshadeMethod(Property.HILLSHADE_METHOD_BASIC),
							hillshadeIlluminationAltitude(
									new Float[]{SlopeShading.LIGHT_ALTITUDE_DEGREES}),
							hillshadeExaggeration(slopeExaggeration(band)),
							hillshadeHighlightColor(new String[]{band.color}),
							hillshadeShadowColor(new String[]{SlopeShading.CLEAR}));
			addLayerBelow(style, layer, belowLayerIds);
		}
	}

	/**
	 * Tints the ground of the base map by elevation, see {@link ColorReliefShading}: a ground,
	 * seen where the tints fade out, which covers the layers of the base map under it, and over it
	 * the tints. Both go under the first of the given layers of the base map it has, or else
	 * under its first labels.
	 */
	private static void addColorRelief(Style style, String... belowLayerIds) {
		addTerrainSource(style);
		BackgroundLayer ground = new BackgroundLayer(GROUND_LAYER_ID)
				.withProperties(backgroundColor(ColorReliefShading.GROUND_COLOR));
		List<ColorReliefShading.Tint> tints = ColorReliefShading.TINTS;
		Expression.Stop[] stops = new Expression.Stop[tints.size()];
		for (int i = 0; i < stops.length; i++) {
			stops[i] = Expression.stop(tints.get(i).elevationMeters, tints.get(i).color);
		}
		// ["elevation"], which the Android API has no shorthand for.
		Expression elevation = new Expression("elevation");
		ColorReliefLayer colorRelief = new ColorReliefLayer(COLOR_RELIEF_LAYER_ID,
				TERRAIN_SOURCE_ID).withProperties(colorReliefColor(
						Expression.interpolate(Expression.linear(), elevation, stops)));
		addLayerBelow(style, ground, belowLayerIds);
		addLayerBelow(style, colorRelief, belowLayerIds);
	}

	/**
	 * Draws the satellite imagery as the ground of the base map, see {@link SatelliteImagery}:
	 * it covers the layers of the base map under it. It goes under the given layer of the base
	 * map, or else under its first labels.
	 */
	private static void addSatelliteImagery(Style style, String belowLayerId) {
		TileSet imageryTiles = new TileSet("3.0.0", SatelliteImagery.TILE_URL);
		imageryTiles.setAttribution(SatelliteImagery.ATTRIBUTION);
		imageryTiles.setMaxZoom(SatelliteImagery.MAX_ZOOM);
		style.addSource(new RasterSource(IMAGERY_SOURCE_ID, imageryTiles,
				SatelliteImagery.TILE_SIZE));
		addLayerBelow(style, new RasterLayer(IMAGERY_LAYER_ID, IMAGERY_SOURCE_ID), belowLayerId);
	}

	/**
	 * @return the exaggeration of the layer of a band of slopes, by the zoom of the terrain tiles
	 * it shades, see {@link SlopeShading.Band#exaggeration}
	 */
	private static Expression slopeExaggeration(SlopeShading.Band band) {
		Expression.Stop[] steps =
				new Expression.Stop[SlopeShading.UNBOOSTED_ZOOM - SlopeShading.HELD_BELOW_ZOOM];
		for (int i = 0; i < steps.length; i++) {
			int tileZoom = SlopeShading.HELD_BELOW_ZOOM + 1 + i;
			steps[i] = Expression.stop(SlopeShading.firstMapZoom(tileZoom),
					band.exaggeration(tileZoom));
		}
		return Expression.step(Expression.zoom(),
				Expression.literal(band.exaggeration(SlopeShading.HELD_BELOW_ZOOM)), steps);
	}

	/**
	 * Adds a layer under the first of the given layers the style has, or else under its first
	 * labels, or else over all of it.
	 */
	static void addLayerBelow(Style style, Layer layer, String... belowLayerIds) {
		String below = null;
		for (String id : belowLayerIds) {
			if (id != null && style.getLayer(id) != null) {
				below = id;
				break;
			}
		}
		if (below == null) {
			for (Layer existing : style.getLayers()) {
				if (existing instanceof SymbolLayer) {
					below = existing.getId();
					break;
				}
			}
		}
		if (below != null) {
			style.addLayerBelow(layer, below);
		} else {
			style.addLayer(layer);
		}
	}

	/**
	 * Adds the terrain tiles as a source, once: the relief shading, the 3D terrain and the
	 * attribution of the terrain the A.R. view places POIs on, or that the slope overlay is made
	 * from, share it. On a map neither shaded nor standing on the 3D terrain, no tile is fetched:
	 * the source only credits the terrain.
	 */
	static void addTerrainSource(Style style) {
		if (style.getSource(TERRAIN_SOURCE_ID) != null) {
			return;
		}
		TileSet terrainTiles = new TileSet("3.0.0", TerrainElevation.TILE_URL);
		terrainTiles.setAttribution(TerrainElevation.ATTRIBUTION);
		terrainTiles.setEncoding(TerrainElevation.ENCODING);
		terrainTiles.setMinZoom(TerrainShading.SOURCE_MIN_ZOOM);
		terrainTiles.setMaxZoom(TerrainElevation.MAX_ZOOM);
		style.addSource(new RasterDemSource(TERRAIN_SOURCE_ID, terrainTiles,
				TerrainElevation.TILE_SIZE));
	}

	/**
	 * @return the 3D terrain the map drapes over, seen once tilted, from the source of
	 * addTerrainSource
	 */
	private static Terrain newTerrain3d() {
		return new Terrain(TERRAIN_SOURCE_ID, TerrainShading.TERRAIN_3D_EXAGGERATION);
	}

	/**
	 * Stands the map on the 3D terrain, or takes it off, and keeps the choice for the maps of its
	 * setting (Profile.terrainKey), this one's next time included. The A.R. minimap keeps its tilt
	 * where it leaves, and takes the one it had where it goes; the other maps keep theirs.
	 */
	private void setTerrain3d(boolean on) {
		saveCamera();
		configs.setBoolean(terrainKey, on);
		applyTerrain3d(on, true);
	}

	/**
	 * Stands the map on the 3D terrain, or takes it off, as its setting says, at the tilt kept for
	 * it there if it keeps one, and shows it on the 3D button. Without a style yet, the style puts
	 * the terrain and the tilt on as it loads, see loadSelectedStyle.
	 */
	private void applyTerrain3d(boolean on, boolean animate) {
		terrain3d = on;
		update3dButton();
		if (map == null || !styleLoaded || map.getStyle() == null) {
			return;
		}
		applyMinZoom(MapStyleRegistry.getStyle(loadedStyleId));
		map.getStyle().setTerrain(on ? newTerrain3d() : null);
		double storedTilt = storedTilt();
		if (Double.isNaN(storedTilt)) {
			return;
		}
		CameraUpdate tilt = CameraUpdateFactory.tiltTo(storedTilt);
		if (animate) {
			animateFromButton(tilt);
		} else {
			map.moveCamera(tilt);
		}
	}

	/**
	 * Washes the 3D button out while the map is off the 3D terrain, as the GPS button while the
	 * map does not follow it, see BUTTON_OFF_TINT.
	 */
	private void update3dButton() {
		ImageView button = container.findViewById(R.id.map3dButton);
		if (button != null) {
			if (terrain3d) {
				button.clearColorFilter();
			} else {
				button.setColorFilter(BUTTON_OFF_TINT);
			}
		}
	}

	/**
	 * Zooms the map out no further than the terrain tiles go, when it is shaded from them or
	 * stands on them, see TerrainShading.MAP_MIN_ZOOM.
	 */
	private void applyMinZoom(MapStyleDefinition style) {
		map.setMinZoomPreference(terrain3d || style.hasTerrainShading()
				? TerrainShading.MAP_MIN_ZOOM : MapLibreConstants.MINIMUM_ZOOM);
	}

	private void initializeOverlayLayers(Style style) {
		style.addImage(OBSERVER_IMAGE_ID, bitmapFromDrawable(R.drawable.ic_my_location));
		style.addImage(OBSERVER_NO_HEADING_IMAGE_ID,
				bitmapFromDrawable(R.drawable.ic_my_location_no_heading));
		style.addImage(TAP_IMAGE_ID, bitmapFromDrawable(R.drawable.ic_tap_marker));
		style.addImage(CLUSTER_IMAGE_ID, bitmapFromDrawable(MarkerUtils.getClusterIcon(parent,
				DisplayableGeoNode.CLUSTER_DEFAULT_COLOR,
				DisplayableGeoNode.CLUSTER_ICON_ALPHA)));
		style.addImage(CLUSTER_FILTERED_IMAGE_ID, bitmapFromDrawable(MarkerUtils.getClusterIcon(
				parent, DisplayableGeoNode.CLUSTER_DEFAULT_COLOR,
				DisplayableGeoNode.CLUSTER_ICON_ALPHA, true)));

		style.addSource(new GeoJsonSource(HULL_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(WAY_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(VIEW_CONE_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(VIEW_RANGE_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(POI_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(OBSERVER_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(TAP_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(EDIT_SOURCE_ID, EMPTY_FEATURE_COLLECTION));
		style.addSource(new GeoJsonSource(CLUSTER_SOURCE_ID, EMPTY_FEATURE_COLLECTION,
				new GeoJsonOptions()
						.withCluster(true)
						.withClusterMaxZoom((int) Math.ceil(MapZoomLevels.AREA_MIN) - 1)
						.withClusterRadius(DisplayableGeoNode.CLUSTER_ICON_DP_SIZE)));

		style.addLayer(new FillLayer(HULL_FILL_LAYER_ID, HULL_SOURCE_ID)
				.withProperties(
						fillColor(Expression.toColor(Expression.get(
								ClimbingGeometryBuilder.HULL_FILL_COLOR_PROPERTY)))));
		style.addLayer(new LineLayer(HULL_OUTLINE_LAYER_ID, HULL_SOURCE_ID)
				.withProperties(
						lineColor(Expression.toColor(Expression.get(
								ClimbingGeometryBuilder.HULL_OUTLINE_COLOR_PROPERTY))),
						lineWidth(HULL_OUTLINE_WIDTH_DP),
						lineJoin(Property.LINE_JOIN_ROUND),
						lineCap(Property.LINE_CAP_ROUND)));
		// The routes mapped as a way are drawn as in the AR view: in the colour of their grade,
		// along a dark edge.
		Expression routeLine = Expression.has(ClimbingGeometryBuilder.WAY_CASING_COLOR_PROPERTY);
		style.addLayer(new LineLayer(WAY_CASING_LAYER_ID, WAY_SOURCE_ID)
				.withFilter(routeLine)
				.withProperties(
						lineColor(Expression.toColor(Expression.get(
								ClimbingGeometryBuilder.WAY_CASING_COLOR_PROPERTY))),
						lineWidth(DisplayableGeoNode.LINE_CASING_WIDTH_DP),
						lineJoin(Property.LINE_JOIN_ROUND),
						lineCap(Property.LINE_CAP_ROUND)));
		style.addLayer(new LineLayer(WAY_LAYER_ID, WAY_SOURCE_ID)
				.withProperties(
						lineColor(Expression.toColor(Expression.get(
								ClimbingGeometryBuilder.WAY_COLOR_PROPERTY))),
						lineWidth(Expression.switchCase(routeLine,
								Expression.literal(DisplayableGeoNode.LINE_WIDTH_DP),
								Expression.literal(WAY_WIDTH_DP))),
						lineJoin(Property.LINE_JOIN_ROUND),
						lineCap(Property.LINE_CAP_ROUND)));
		// Ground overlay for the AR field of view: the cone is drawn under the markers so the POIs
		// it covers stay readable.
		style.addLayer(new FillLayer(VIEW_CONE_LAYER_ID, VIEW_CONE_SOURCE_ID)
				.withProperties(
						fillColor(VIEW_CONE_COLOR),
						fillOpacity(VIEW_CONE_FILL_OPACITY)));
		style.addLayer(new LineLayer(VIEW_RANGE_LAYER_ID, VIEW_RANGE_SOURCE_ID)
				.withProperties(
						lineColor(VIEW_CONE_COLOR),
						lineOpacity(VIEW_RANGE_LINE_OPACITY),
						lineWidth(VIEW_RANGE_LINE_WIDTH_DP),
						lineJoin(Property.LINE_JOIN_ROUND),
						lineCap(Property.LINE_CAP_ROUND)));
		// The location and tap markers sit above the hulls but under the POIs, so they never hide
		// a pin. How far off the heading may be fans out under the location arrow, and turns with
		// it.
		style.addLayer(new SymbolLayer(HEADING_ACCURACY_LAYER_ID, OBSERVER_SOURCE_ID)
				.withFilter(Expression.has(HEADING_ACCURACY_IMAGE_PROPERTY))
				.withProperties(
						iconImage(Expression.get(HEADING_ACCURACY_IMAGE_PROPERTY)),
						iconAnchor(Property.ICON_ANCHOR_CENTER),
						iconRotate(Expression.get(ROTATION_PROPERTY)),
						iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
						iconAllowOverlap(true),
						iconIgnorePlacement(true)));
		style.addLayer(new SymbolLayer(OBSERVER_LAYER_ID, OBSERVER_SOURCE_ID)
				.withProperties(
						// Without a heading, a dot instead of an arrow pointing nowhere in
						// particular.
						iconImage(Expression.switchCase(
								Expression.has(ROTATION_PROPERTY),
								Expression.literal(OBSERVER_IMAGE_ID),
								Expression.literal(OBSERVER_NO_HEADING_IMAGE_ID))),
						iconAnchor(Property.ICON_ANCHOR_CENTER),
						// The rotation is the compass heading, so the arrow is aligned to the map
						// and turns with it whatever the map's own rotation.
						iconRotate(Expression.get(ROTATION_PROPERTY)),
						iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
						iconAllowOverlap(true),
						iconIgnorePlacement(true)));
		style.addLayer(new SymbolLayer(TAP_LAYER_ID, TAP_SOURCE_ID)
				.withProperties(
						iconImage(TAP_IMAGE_ID),
						iconAnchor(Property.ICON_ANCHOR_CENTER),
						// Lies flat on the map when it is tilted, as the location marker, whose
						// rotation alignment brings this along. This one has no heading, so it does
						// not turn with the map.
						iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP),
						iconAllowOverlap(true),
						iconIgnorePlacement(true)));
		style.addLayer(new SymbolLayer(POI_LAYER_ID, POI_SOURCE_ID)
				.withProperties(
						// POI pins and relation label pins share this layer so they depth-sort
						// together.
						iconImage(Expression.coalesce(Expression.get(ICON_PROPERTY),
								Expression.get(ClimbingGeometryBuilder.LABEL_ICON_PROPERTY))),
						iconAnchor(Property.ICON_ANCHOR_BOTTOM),
						iconAllowOverlap(true),
						iconIgnorePlacement(true),
						// Pins lower on screen (closer to the viewer) draw over the ones behind
						// them.
						symbolZOrder(Property.SYMBOL_Z_ORDER_VIEWPORT_Y)));
		// Below the area level every climbing POI is aggregated; single POIs show a count of one.
		SymbolLayer clusterLayer = new SymbolLayer(CLUSTER_LAYER_ID, CLUSTER_SOURCE_ID)
				.withProperties(
						iconImage(CLUSTER_IMAGE_ID),
						iconAnchor(Property.ICON_ANCHOR_CENTER),
						iconAllowOverlap(true),
						iconIgnorePlacement(true),
						textField(Expression.switchCase(
								Expression.has(CLUSTER_COUNT_PROPERTY),
								clusterCountLabel(),
								Expression.literal("1"))),
						textFont(new String[]{"Noto Sans Bold"}),
						textSize(CLUSTER_TEXT_SIZE_SP),
						textColor(Color.BLACK),
						textHaloColor(Color.WHITE),
						// The halo is measured in the style's own density independent pixels, so
						// the marker outline size applies here without a density conversion.
						textHaloWidth(DisplayableGeoNode.MARKER_TEXT_OUTLINE_DP),
						textAllowOverlap(true),
						textIgnorePlacement(true));
		clusterLayer.setMaxZoom(MapZoomLevels.AREA_MIN);
		if (forceGhostPois) {
			// Faded out as the editors' pins: the bubble to their alpha, as its image has an
			// alpha of its own, and its count.
			clusterLayer.setProperties(
					iconOpacity((float) DisplayableGeoNode.POI_ICON_ALPHA_HIDDEN
							/ DisplayableGeoNode.CLUSTER_ICON_ALPHA),
					textOpacity(DisplayableGeoNode.GHOST_VIEW_ALPHA));
		}
		style.addLayer(clusterLayer);
		style.addLayer(new SymbolLayer(EDIT_LAYER_ID, EDIT_SOURCE_ID)
				.withProperties(
						iconImage(Expression.get(ICON_PROPERTY)),
						iconAnchor(Property.ICON_ANCHOR_BOTTOM),
						iconAllowOverlap(true),
						iconIgnorePlacement(true)));
		editMarkerImageCount = 0;
		renderEditMarkers();
		updateViewCone();
	}

	/**
	 * A cluster's count, short enough for its bubble: as it is below a thousand, then in thousands,
	 * with one decimal below ten thousand ("1.5k") and none from there ("17k").
	 * <p>
	 * MapLibre's own "point_count_abbreviated" is not used, as it writes the counts from ten
	 * thousand with six decimals ("16.579000k").
	 */
	private static Expression clusterCountLabel() {
		Expression count = Expression.get(CLUSTER_COUNT_PROPERTY);
		Expression thousandsSuffix = Expression.literal("k");
		return Expression.step(count,
				Expression.toString(count),
				Expression.stop(1000, Expression.concat(
						Expression.toString(Expression.division(
								Expression.round(Expression.division(count,
										Expression.literal(100))),
								Expression.literal(10))),
						thousandsSuffix)),
				Expression.stop(10000, Expression.concat(
						Expression.toString(Expression.round(Expression.division(count,
								Expression.literal(1000)))),
						thousandsSuffix)));
	}

	/**
	 * @return the style selected for this map, see Profile.styleKey: that of the other maps for an
	 * editor's until the user picks one in an editor
	 */
	private MapStyleDefinition getSelectedStyle() {
		String styleId = configs.getString(styleKey);
		return MapStyleRegistry.getStyle(
				styleId != null ? styleId : configs.getString(Configs.ConfigKey.mapStyleId));
	}

	/**
	 * Shows the style selected now, when another map with the same setting, see Profile.styleKey,
	 * changed it while over this one.
	 */
	private void reloadStyleIfChanged() {
		// Without a map yet, it loads the selected style once it has one.
		if (map == null || loadedStyleId == null) {
			return;
		}
		if (!loadedStyleId.equals(getSelectedStyle().getId())) {
			// Once loaded, the style puts the camera back to the one kept for the profile, which
			// may be that of the other map by now.
			saveCamera();
			styleLoaded = false;
			loadSelectedStyle();
		}
	}

	private void selectNextStyle() {
		List<MapStyleDefinition> styles = MapStyleRegistry.getAvailableStyles();
		int nextIndex = (styles.indexOf(getSelectedStyle()) + 1) % styles.size();
		configs.setString(styleKey, styles.get(nextIndex).getId());
		// As in reloadStyleIfChanged: the camera kept for the profile may be that of another map
		// by now, as after an editor opened over this one was closed.
		saveCamera();
		styleLoaded = false;
		loadSelectedStyle();
	}

	private void setRotationMode(RotationMode mode) {
		boolean followedCompass = rotationMode == RotationMode.AUTO;
		boolean followsCompass = mode == RotationMode.AUTO;
		rotationMode = mode;
		session.rotationMode = mode;
		applyRotationMode();
		if (onFollowCompassChangeListener != null && followsCompass != followedCompass) {
			onFollowCompassChangeListener.onFollowCompassChange(followsCompass);
		}
	}

	private void applyRotationMode() {
		if (map == null) {
			return;
		}

		map.getUiSettings().setRotateGesturesEnabled(true);
		if (rotationMode == RotationMode.STATIC) {
			rotateCamera(0);
		}
		updateCompassButton();
	}

	/**
	 * @param location where the observer is, which can still be the made-up position, see
	 *                 isObserverKnown
	 */
	public void onLocationChange(MapCoordinate location) {
		observerLocation = location;
		updateObserverMarker();
		updateViewCone();
		if (staysOnObserver(followObserver, observerLocation) && buttonAnimation == null) {
			centerOnObserver();
			// The recentering animations keep cancelling each other while moving, so the camera
			// may not go idle until the observer stops.
			refreshForView();
		}
	}

	/**
	 * Draws a translucent cone centred on the observer covering the given field of view and a
	 * circle outline at the given range. Both are geographic shapes, so they follow the map
	 * rotation. A field of view or range of zero hides them, and so does an unknown position, see
	 * isObserverKnown.
	 */
	public void setViewCone(double fieldOfViewDegrees, double rangeMeters) {
		viewConeFieldOfViewDegrees = fieldOfViewDegrees;
		viewConeRangeMeters = rangeMeters;
		updateViewCone();
	}

	/**
	 * Opens the map zoomed out far enough to show a circle of this radius around the observer.
	 * It is only the default: once this session has a camera for the profile it is restored
	 * instead, so the user's zoom is kept.
	 */
	public void setInitialZoomToFitRadius(double radiusMeters) {
		initialFitRadiusMeters = radiusMeters;
		initialFitPending = radiusMeters > 0 && session.camera == null;
		applyInitialFit();
	}

	private void applyInitialFit() {
		if (!initialFitPending || !styleLoaded || map == null) {
			return;
		}

		if (mapView.getWidth() == 0 || mapView.getHeight() == 0) {
			// The style can finish loading before the first layout pass, and the fit needs the
			// view size. One retry is enough: the post runs once the pending pass is done.
			if (!initialFitWaitingForLayout) {
				initialFitWaitingForLayout = true;
				mapView.post(this::applyInitialFit);
			}
			return;
		}

		Vector2d offset = GeoUtils.latLongOffset(observerLocation.getLatitude(),
				new Vector2d(initialFitRadiusMeters, initialFitRadiusMeters));
		LatLngBounds bounds = new LatLngBounds(
				observerLocation.getLatitude() + offset.y,
				observerLocation.getLongitude() + offset.x,
				observerLocation.getLatitude() - offset.y,
				observerLocation.getLongitude() - offset.x);
		int padding = Globals.convertDpToPixel(FIT_RADIUS_PADDING_DP).intValue();
		CameraPosition fitted = map.getCameraForLatLngBounds(bounds,
				new int[]{padding, padding, padding, padding});
		if (fitted == null) {
			return;
		}

		initialFitPending = false;
		moveCamera(observerLocation, fitted.zoom, currentBearing(), false);
	}

	/**
	 * @param orientation the azimuth the map shows, one of those of the event
	 * @param event       the orientation it is from, for how far off it may be and whether the
	 *                    compass can be trusted at all
	 */
	public void onOrientationChange(Vector4d orientation,
	                                OrientationManager.OrientationEvent event) {
		lastSensorHeadingDegrees = orientation.x;
		lastHeadingAccuracyDegrees = event.headingAccuracyDegrees;
		if (compassStatusBadge != null) {
			compassStatusBadge.setStatus(event.compassStatus);
		}
		if (compassBlur != null) {
			compassBlur.setConfidence(HeadingConfidence.of(event.headingUncertaintyDegrees,
					compassBlur.getConfidence()));
		}
		updateCompassAccuracyArc();
		if (rotationMode == RotationMode.AUTO && map != null) {
			if (buttonAnimation == null
					&& cameraBearingChanged(map.getCameraPosition().bearing, orientation.x)) {
				rotateCamera(orientation.x);
			}
			ImageView compassButton = container.findViewById(R.id.compassButton);
			if (compassButton != null) {
				compassButton.setRotation(-(float) orientation.x);
			}
		}
		updateObserverMarker();
		updateViewCone();
	}

	public void centerOnLocation(MapCoordinate location) {
		centerOnLocation(location, CENTER_ON_LOCATION_ZOOM_LEVEL);
	}

	public void centerOnLocation(MapCoordinate location, double zoom) {
		centerOn(location, zoom, true);
	}

	private void centerOn(MapCoordinate location, double zoom, boolean animate) {
		// Asked late, as by a task of a closed screen: without a map, the place would be kept as
		// the camera the profile's next map opens on, and its following of the GPS as off.
		if (destroyed) {
			return;
		}
		// The last place asked for wins over bounds still waiting to be fitted.
		pendingFit = null;
		tapLocation = location;
		setFollowObserver(false);
		if (map == null) {
			session.camera = new MapCameraState(location, zoom, 0,
					session.camera != null ? session.camera.getTilt() : openingTilt());
			return;
		}
		if (!styleLoaded) {
			// Once loaded, the style puts the camera back to the one kept for the profile, or
			// on the observer without one (see loadSelectedStyle): an editor whose element was
			// read before that would open on the user's position instead of on the element.
			session.camera = new MapCameraState(location, zoom, currentBearing());
		}
		moveCamera(location, zoom, currentBearing(), animate);
		if (showTapMarker) {
			updateTapMarker();
		}
	}

	/**
	 * Centers on the bounds and zooms to fit them, with the zoom clamped to [minZoom, maxZoom]
	 * (e.g. so a relation's label stays visible). While the map opens, before its style and its
	 * size are known, it shows their center at maxZoom, then fits them once it can.
	 */
	public void centerOnBounds(MapBounds bounds, double minZoom, double maxZoom) {
		if (fitBounds(new BoundsFit(bounds, minZoom, maxZoom), true)) {
			return;
		}
		centerOn(bounds.getCenter(), maxZoom, true);
		pendingFit = new BoundsFit(bounds, minZoom, maxZoom);
		pendingFitWaitingForLayout = false;
		applyPendingFit();
	}

	/** Fits the bounds waiting since the map opened, see centerOnBounds. */
	private void applyPendingFit() {
		if (pendingFit == null || !styleLoaded || map == null) {
			return;
		}
		if (mapView.getWidth() == 0 || mapView.getHeight() == 0) {
			// As for the initial fit: one retry per fit, once the pending layout pass is done.
			if (!pendingFitWaitingForLayout) {
				pendingFitWaitingForLayout = true;
				mapView.post(this::applyPendingFit);
			}
			return;
		}
		// Not animated: the map is only just showing.
		fitBounds(pendingFit, false);
	}

	/**
	 * @return whether the map could fit the bounds, which takes its style and its size
	 */
	private boolean fitBounds(BoundsFit fit, boolean animate) {
		if (map == null || !styleLoaded || mapView.getWidth() == 0 || mapView.getHeight() == 0) {
			return false;
		}
		MapBounds bounds = fit.bounds();
		MapCoordinate center = bounds.getCenter();
		double zoom = fit.maxZoom();
		int padding = Globals.convertDpToPixel(FIT_RADIUS_PADDING_DP).intValue();
		// MapLibre takes bounds across the antimeridian with the east side past 180.
		CameraPosition fitted = map.getCameraForLatLngBounds(new LatLngBounds(
						bounds.getNorth(), bounds.getWest() + bounds.getLongitudeSpan(),
						bounds.getSouth(), bounds.getWest()),
				new int[]{padding, padding, padding, padding});
		if (fitted != null) {
			zoom = fitted.zoom;
			if (fitted.target != null) {
				center = fromLatLng(fitted.target.wrap());
			}
		}
		centerOn(center, Math.max(fit.minZoom(), Math.min(fit.maxZoom(), zoom)), animate);
		return true;
	}

	/** Bounds to fit, with the zoom clamped to [minZoom, maxZoom], see centerOnBounds. */
	private record BoundsFit(MapBounds bounds, double minZoom, double maxZoom) {
	}

	/**
	 * @return the zoom level the map shows, or will once it shows
	 */
	public double getZoom() {
		if (map != null && styleLoaded) {
			return map.getCameraPosition().zoom;
		}
		return session.camera != null ? session.camera.getZoom() : DEFAULT_ZOOM_LEVEL;
	}

	/**
	 * Zooms the map where it is and as it is turned, instead of fitting the initial radius.
	 */
	public void setZoom(double zoom) {
		initialFitPending = false;
		if (map == null || !styleLoaded) {
			// The camera the style applies once loaded.
			MapCameraState camera = session.camera;
			session.camera = camera != null
					? new MapCameraState(camera.getCenter(), zoom, camera.getBearing(),
					camera.getTilt())
					: new MapCameraState(observerLocation, zoom, 0, openingTilt());
			return;
		}
		CameraPosition camera = map.getCameraPosition();
		moveCamera(fromLatLng(camera.target), zoom, camera.bearing, false);
	}

	public MapCoordinate getTapLocation() {
		return tapLocation;
	}

	/**
	 * Loads the data for the view from the database and draws it: the pins, clusters, hulls and
	 * lines in an area padded past the view, so that a small move needs no loading (see
	 * refreshForView). The routes are only numbered from CRAG_MIN, see RELOAD_ZOOM_LEVELS.
	 */
	public void invalidateData() {
		if (!styleLoaded || map == null) {
			return;
		}

		if (updateTask != null) {
			updateTask.cancel();
		}
		final MapBounds loadBounds = getVisibleBounds().padded(LOAD_BOUNDS_PADDING);
		loadedBounds = loadBounds;
		final double visibleZoom = map.getCameraPosition().zoom;
		loadedZoom = visibleZoom;
		dataLoaded = false;
		dataTaskRunning = true;
		setLoading(true);
		updateTask = new UiRelatedTask<Boolean>() {
			@Override
			protected Boolean doWork() {
				visiblePois.clear();
				// One load reads each element once, see CachedDataManager. The geometry goes
				// first: its collections and their nodes are most of what the pins, the route
				// relations and the route numbers read.
				CachedDataManager data = new CachedDataManager();
				ClimbingGeometryBuilder.Loaded loadedGeometry =
						climbingGeometryBuilder.loadWithZooms(parent, loadBounds, data);
				List<ClimbingGeometryBuilder.GeometrySpec> climbingGeometry =
						loadedGeometry.geometries;
				// A cancelled load stops at its next step, so that the load replacing it, or the
				// map of the next screen, gets the map thread sooner. What it returns is dropped,
				// see UiRelatedTask, and what it leaves half loaded is loaded again by the load
				// replacing it, or left as it is once the map is destroyed.
				if (isCanceled()) {
					return false;
				}
				boolean loaded = data.loadDisplayableNodesBBox(parent, loadBounds, visiblePois);
				if (!isCanceled()) {
					List<RouteRelation> routeRelations =
							RouteRelation.load(parent, loadBounds, data);
					if (isCanceled()) {
						return false;
					}
					for (RouteRelation routeRelation : routeRelations) {
						addRouteRelation(visiblePois, routeRelation);
					}
					// Their pins are loaded too: where the routes are all relations of unnamed
					// nodes, nothing else may be, and the view would not be drawn.
					loaded |= !routeRelations.isEmpty();
					Map<Long, RouteRelation> pitchRoutes = RouteRelation.byPitch(routeRelations);
					// Pins only show close in, and numbering every crag of a wide view is costly.
					RouteNumbers routeNumbers = visibleZoom >= MapZoomLevels.CRAG_MIN
							? RouteNumbers.load(parent, loadBounds, data) : RouteNumbers.NONE;
					if (isCanceled()) {
						return false;
					}
					for (DisplayableGeoNode poi : visiblePois.values()) {
						poi.setRouteNumber(routeNumbers.of(poi.geoNode));
					}
					loadedRouteNumbers = routeNumbers;
					loadedPitchRoutes = pitchRoutes;
					pendingClimbingGeometry = climbingGeometry;
					for (ClimbingGeometryBuilder.GeometrySpec geometry : pendingClimbingGeometry) {
						// The pitches of a route relation leave the start and the top to the
						// route.
						if (geometry.route != null
								&& !pitchRoutes.containsKey(geometry.collection.osmID)) {
							addRouteWay(visiblePois, geometry.route);
							// Their pins are loaded too: where the routes are all ways from
							// bare bottoms, as the OSM wiki maps them, no node may have a pin
							// of its own, and the view would not be drawn.
							loaded = true;
						}
					}
					addPitchAnchors(visiblePois, pendingClimbingGeometry, pitchRoutes);
					Map<Long, RouteWay.Start> starts = new HashMap<>();
					for (DisplayableGeoNode poi : visiblePois.values()) {
						if (poi.geoNode instanceof RouteWay.Start) {
							starts.put(poi.geoNode.getID(), (RouteWay.Start) poi.geoNode);
						}
					}
					loadedStarts = starts;
					Map<Long, Float> poiMinZooms = poiMinZooms(visiblePois.values(),
							loadedGeometry.zooms, pendingClimbingGeometry, pitchRoutes);
					loadedPoiMinZooms = poiMinZooms;
					// Only the editors draw edit markers.
					loadedHulls = forceGhostPois ? hullsByCollection(pendingClimbingGeometry)
							: Collections.emptyMap();
					Set<Float> zoomLevels =
							ClimbingGeometryBuilder.zoomLevels(pendingClimbingGeometry);
					// Where the pins show, those of the nodes of each crag and area at a zoom of
					// their own, and where the clusters stand in for them.
					zoomLevels.addAll(poiMinZooms.values());
					zoomLevels.add(MapZoomLevels.POI_AND_ROUTE_MIN);
					zoomLevels.add(MapZoomLevels.AREA_MIN);
					displayZoomLevels = zoomLevels;
					prepareClimbingGeometry(visibleZoom, this::isCanceled);
				}
				return loaded || visiblePois.isEmpty() || isCanceled();
			}

			@Override
			protected void thenDoUiRelatedWork(Boolean completed) {
				onDataPrepared(completed && !isCanceled());
			}
		};
		Constants.MAP_EXECUTOR.execute(updateTask);
	}

	/**
	 * Draws the loaded data again for the zoom the map is at, where it needs no loading: the
	 * hulls, lines and labels in view at that zoom, the clusters and the pins.
	 */
	private void redrawLoadedForZoom() {
		final double visibleZoom = map.getCameraPosition().zoom;
		dataTaskRunning = true;
		setLoading(true);
		updateTask = new UiRelatedTask<Boolean>() {
			@Override
			protected Boolean doWork() {
				prepareClimbingGeometry(visibleZoom, this::isCanceled);
				return !isCanceled();
			}

			@Override
			protected void thenDoUiRelatedWork(Boolean completed) {
				onDataPrepared(completed && !isCanceled());
			}
		};
		Constants.MAP_EXECUTOR.execute(updateTask);
	}

	/**
	 * Builds what the layers draw of the loaded climbing geometry and POIs at the zoom. Runs off
	 * the UI thread, after the data is loaded.
	 *
	 * @param canceled whether the task building it is cancelled: it then stops at the next layer,
	 *                 as nothing of it is drawn, see invalidateData
	 */
	private void prepareClimbingGeometry(double zoom, BooleanSupplier canceled) {
		pendingClimbingZoom = zoom;
		preparedStartSteps = startSteps;
		Set<String> edited = editedCollections;
		preparedEditedCollections = edited;
		pendingHullGeoJson = climbingGeometryBuilder.buildHullGeoJson(
				pendingClimbingGeometry, zoom, geometry -> isHullGhost(geometry, edited));
		if (canceled.getAsBoolean()) {
			return;
		}
		List<ClimbingGeometryBuilder.GeometrySpec> labels =
				hullLabelsToShow(pendingClimbingGeometry, zoom);
		pendingHullLabels = labels;
		pendingHullLabelFeatures = climbingGeometryBuilder.buildHullLabelFeatures(labels, zoom);
		// Their pins are drawn here, off the UI thread, as those of the POIs: a wide view may
		// show many at once.
		Map<String, Bitmap> bitmaps = new HashMap<>();
		for (ClimbingGeometryBuilder.GeometrySpec geometry : labels) {
			if (canceled.getAsBoolean()) {
				return;
			}
			String imageId = geometry.getLabelImageId();
			if (registeredHullLabelImages.contains(imageId) || bitmaps.containsKey(imageId)) {
				continue;
			}
			Bitmap bitmap = hullLabelBitmaps.get(imageId);
			if (bitmap == null) {
				bitmap = createRelationLabelBitmap(geometry);
				hullLabelBitmaps.put(imageId, bitmap);
			}
			bitmaps.put(imageId, bitmap);
		}
		pendingHullLabelBitmaps = bitmaps;
		if (canceled.getAsBoolean()) {
			return;
		}
		NodeDisplayFilters.Settings filters = displayFilters();
		pendingWayGeoJson = climbingGeometryBuilder.buildWayGeoJson(
				pendingClimbingGeometry, zoom,
				geometry -> isRouteGhost(geometry, loadedPitchRoutes, edited, filters),
				geometry -> isOtherRouteOfStart(geometry, filters));
		if (canceled.getAsBoolean()) {
			return;
		}
		pendingClusterGeoJson = buildClusterGeoJson(zoom, filters);
	}

	/**
	 * Draws what a task loaded or prepared, then checks the view it is for is still the one
	 * shown: the camera may have moved on meanwhile.
	 */
	private void onDataPrepared(boolean completed) {
		dataTaskRunning = false;
		if (completed) {
			dataLoaded = true;
			drawnHulls = loadedHulls;
			renderClimbingGeometry();
			renderClusters();
			renderMarkers();
			if (!editMarkerPois.isEmpty()) {
				// A crag or area goes where its hull loaded puts its pin.
				publishEditMarkers();
			}
		}
		setLoading(false);
		if (!completed) {
			return;
		}
		if (preparedEditedCollections != editedCollections && styleLoaded && map != null) {
			// The edit markers changed while the hulls and lines were drawn.
			redrawLoadedForZoom();
		} else {
			if (preparedStartSteps != startSteps) {
				// A pin of a start stepped while the lines were drawn.
				redrawRouteWays();
			}
			refreshForView();
		}
	}

	/**
	 * Pins a route mapped as a way, as the AR view does. At its top, the anchor pin, in place of a
	 * route_top pin on the same node, and one for all the routes ending at the node. The top goes
	 * with the line, so it shows even when the bottom of a long route is beyond the loaded area.
	 * At its bottom, when that node has no pin of its own, the route, see RouteWay.Start.
	 */
	static void addRouteWay(Map<Long, DisplayableGeoNode> pois, RouteWay route) {
		if (route.start != null) {
			addStart(pois, route.start);
		}
		addTop(pois, route.top);
	}

	/**
	 * Pins the start of a route mapped as a way, see RouteWay.Start: in place of the top of other
	 * routes on the same node, as a pin of a node of its own would be, and with the routes
	 * starting there too, whose pin steps through them, see RouteStartPins. A route relation
	 * starting there keeps its pin.
	 */
	private static void addStart(Map<Long, DisplayableGeoNode> pois, RouteWay.Start start) {
		long markerId = markerId(start);
		DisplayableGeoNode pinned = pois.get(markerId);
		if (pinned != null && pinned.geoNode instanceof RouteWay.Start) {
			RouteWay.Start merged = ((RouteWay.Start) pinned.geoNode).with(start);
			if (merged != pinned.geoNode) {
				pois.put(markerId, new DisplayableGeoNode(merged));
			}
		} else if (pinned == null || pinned.geoNode instanceof RouteWay.Top) {
			pois.put(markerId, new DisplayableGeoNode(start));
		}
	}

	/**
	 * Pins a route relation, as the AR view does: the route at its start, in place of any pin on
	 * the same node, and its top as that of a route mapped as a way, see addRouteWay.
	 */
	static void addRouteRelation(Map<Long, DisplayableGeoNode> pois, RouteRelation route) {
		pois.put(markerId(route.start), new DisplayableGeoNode(route.start));
		addTop(pois, route.top);
	}

	/**
	 * Pins the anchors between the pitches of the route relations, as the AR view does: the
	 * anchor pin of the pitches starting from each, see RouteRelation.anchors, as the top of a
	 * route, see addRouteWay, and one with it where routes end at the same node.
	 *
	 * @param pitchRoutes the route relations by the IDs of their pitches
	 */
	static void addPitchAnchors(Map<Long, DisplayableGeoNode> pois,
	                            List<ClimbingGeometryBuilder.GeometrySpec> geometries,
	                            Map<Long, RouteRelation> pitchRoutes) {
		Map<RouteWay, RouteRelation> pitches = new LinkedHashMap<>();
		for (ClimbingGeometryBuilder.GeometrySpec geometry : geometries) {
			RouteRelation routeRelation = geometry.route != null
					? pitchRoutes.get(geometry.collection.osmID) : null;
			if (routeRelation != null) {
				pitches.put(geometry.route, routeRelation);
			}
		}
		for (RouteWay.Top anchor : RouteRelation.anchorsOf(pitches)) {
			addTop(pois, anchor);
		}
	}

	private static void addTop(Map<Long, DisplayableGeoNode> pois, RouteWay.Top top) {
		DisplayableGeoNode pinned = pois.get(markerId(top));
		if (pinned != null && pinned.geoNode instanceof RouteWay.Top) {
			// Another route ends at the node: they share the pin.
			pois.put(markerId(top),
					new DisplayableGeoNode(((RouteWay.Top) pinned.geoNode).with(top)));
		} else if (pinned == null || pinned.geoNode.isRouteTop()) {
			// The top of a pitch can be the bottom of the next one, which keeps its pin, its own
			// or the start of its route, see addStart.
			pois.put(markerId(top), new DisplayableGeoNode(top));
		}
	}

	/**
	 * Whether the POI shows as a ghost. The start of a route relation goes with the route, the
	 * top of routes with the last of them the display filters leave, and the anchor pitches
	 * start from with their routes.
	 *
	 * @param filters the display filters, see displayFilters
	 */
	private boolean isGhost(GeoNode poi, NodeDisplayFilters.Settings filters) {
		if (forceGhostPois) {
			return true;
		}
		for (GeoNode route : RouteStandIn.filteredBy(poi)) {
			if (filters.matches(route)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * The display filters as they are set now, to test all the POIs of one drawing against, see
	 * isGhost: reading them takes the stored settings apart, too much to do for each pin of a
	 * wide view. Null in the editors, which fade every pin out whatever the filters, and read
	 * none.
	 */
	private NodeDisplayFilters.Settings displayFilters() {
		return forceGhostPois ? null : NodeDisplayFilters.read(configs);
	}

	/**
	 * Whether the hull of a crag or area fades out, as its pin does: in the editors, all but
	 * those of what is being edited; elsewhere, those the display filters leave no route of.
	 *
	 * @param edited the collections being edited, see editedCollections
	 */
	private boolean isHullGhost(ClimbingGeometryBuilder.GeometrySpec geometry,
	                            Set<String> edited) {
		if (forceGhostPois) {
			return geometry.collection == null || !edited.contains(
					ClimbingGeometryBuilder.collectionKey(geometry.collection));
		}
		return geometry.isFilteredOut();
	}

	/**
	 * Whether the line of a route mapped as a way fades, as one of the others of the routes
	 * starting at its bottom, whose pin shows another, see RouteStartPicks.fades. Read off the
	 * UI thread, where the lines are drawn.
	 *
	 * @param filters the display filters, see displayFilters
	 */
	private boolean isOtherRouteOfStart(ClimbingGeometryBuilder.GeometrySpec geometry,
	                                    NodeDisplayFilters.Settings filters) {
		return geometry.route.start != null && RouteStartPicks.shared().fades(
				loadedStarts.get(geometry.route.start.getID()),
				route -> !isGhost(route, filters), geometry.route.details);
	}

	/**
	 * A pin of a start stepped to another route: draws the pins, and the lines of the routes
	 * mapped as ways, anew.
	 */
	private void onStartPicked() {
		startSteps++;
		renderMarkers();
		redrawRouteWays();
	}

	/**
	 * Draws the lines of the routes mapped as ways anew, as the loaded geometry was last
	 * prepared, for the routes the pins of the starts show now, see isOtherRouteOfStart. While a
	 * task prepares the geometry, it draws them once done, see onDataPrepared.
	 */
	private void redrawRouteWays() {
		if (!styleLoaded || map == null || !dataLoaded || dataTaskRunning) {
			return;
		}
		if (routeWayTask != null) {
			routeWayTask.cancel();
		}
		final int steps = startSteps;
		routeWayTask = new UiRelatedTask<String>() {
			@Override
			protected String doWork() {
				// On the map executor, as the geometry it reads.
				Set<String> edited = preparedEditedCollections;
				NodeDisplayFilters.Settings filters = displayFilters();
				return climbingGeometryBuilder.buildWayGeoJson(pendingClimbingGeometry,
						pendingClimbingZoom,
						geometry -> isRouteGhost(geometry, loadedPitchRoutes, edited, filters),
						geometry -> isOtherRouteOfStart(geometry, filters));
			}

			@Override
			protected void thenDoUiRelatedWork(String geoJson) {
				// A task preparing the geometry since draws them itself.
				if (isCanceled() || dataTaskRunning || map == null || map.getStyle() == null) {
					return;
				}
				pendingWayGeoJson = geoJson;
				preparedStartSteps = steps;
				GeoJsonSource waySource = map.getStyle().getSourceAs(WAY_SOURCE_ID);
				if (waySource != null) {
					waySource.setGeoJson(geoJson);
				}
			}
		};
		Constants.MAP_EXECUTOR.execute(routeWayTask);
	}

	/**
	 * Whether the line of a route mapped as a way fades out, along with its pins. Without a pin of
	 * its own at its bottom, the way itself holds the details of the route, see RouteWay.details,
	 * which its start and its top go by too. A pitch of a route relation goes with the route. In
	 * the editors, only the routes being edited keep their colours.
	 *
	 * @param pitchRoutes the route relations by the IDs of their pitches
	 * @param edited      the collections being edited, see editedCollections
	 * @param filters     the display filters, see displayFilters
	 */
	private boolean isRouteGhost(ClimbingGeometryBuilder.GeometrySpec geometry,
	                             Map<Long, RouteRelation> pitchRoutes, Set<String> edited,
	                             NodeDisplayFilters.Settings filters) {
		RouteRelation routeRelation = pitchRoutes.get(geometry.collection.osmID);
		if (forceGhostPois) {
			return !edited.contains(routeRelation != null
					? ClimbingGeometryBuilder.collectionKey(routeRelation.route)
					: ClimbingGeometryBuilder.collectionKey(geometry.collection));
		}
		if (routeRelation != null) {
			return isGhost(routeRelation.route, filters);
		}
		return isGhost(geometry.route.details, filters);
	}

	/**
	 * Shows the data for the view as it is now, loading it again only when needed: once the view
	 * leaves the padded area loaded last time, the zoom crosses a level at which more is
	 * loaded, or the view has zoomed in well past the one it was loaded for, see
	 * isZoomedInPastLoad. A zoom crossing a level at which what is drawn of the loaded data
	 * changes is drawn from it. Following the observer or the compass moves the camera many
	 * times a second, and a pan or a zoom seldom needs the database again.
	 */
	private void refreshForView() {
		if (!styleLoaded || map == null) {
			return;
		}
		updateSlopeOverlay();
		MapBounds visible = getVisibleBounds();
		double zoom = map.getCameraPosition().zoom;
		boolean covered = loadedBounds != null
				&& loadedBounds.contains(new MapCoordinate(visible.getNorth(), visible.getEast()))
				&& loadedBounds.contains(new MapCoordinate(visible.getSouth(), visible.getWest()))
				&& !MapZoomLevels.crosses(loadedZoom, zoom, RELOAD_ZOOM_LEVELS)
				&& !isZoomedInPastLoad(loadedZoom, zoom);
		if (!covered || (!dataTaskRunning && !dataLoaded)) {
			invalidateData();
			return;
		}
		if (dataTaskRunning) {
			// What the task prepares covers the view; it is checked again once drawn, see
			// onDataPrepared.
			return;
		}
		if (MapZoomLevels.crosses(pendingClimbingZoom, zoom, displayZoomLevels)) {
			redrawLoadedForZoom();
		}
	}

	/**
	 * Whether the view has zoomed in so far past the zoom its data was loaded at that the data
	 * is loaded again for it. The map draws the pin of everything loaded that shows at the
	 * zoom, each an image of its own, wherever it is in the loaded area: zoomed in from a wide
	 * view with no loading, that is every crag of a region hundreds of times the screen, and
	 * all its nodes kept in memory, which the app runs out of. Loaded again, it holds and draws
	 * what is in and around the view.
	 */
	static boolean isZoomedInPastLoad(double loadedZoom, double zoom) {
		return zoom - loadedZoom >= RELOAD_ZOOM_IN_LEVELS;
	}

	/** Has the slope overlay cover what the map shows now. */
	private void updateSlopeOverlay() {
		if (slopeOverlay != null) {
			slopeOverlay.onViewChanged(getVisibleBounds(), map.getCameraPosition().zoom);
		}
	}

	/** The part of the map on screen, or null before the map is ready. */
	public MapBounds getVisibleBounds() {
		if (map == null) {
			return null;
		}
		LatLngBounds bounds = map.getProjection().getVisibleRegion().latLngBounds;
		return MapBounds.fromUnwrapped(bounds.getLatNorth(), bounds.getLonEast(),
				bounds.getLatSouth(), bounds.getLonWest());
	}

	/**
	 * Also fills {@link #pendingClusterPois}, so a tapped cluster's leaves can be resolved back to
	 * their POIs. The POIs a display filter fades out are left out, so the clusters count only
	 * those that match, and wear the filter badge for it.
	 *
	 * @param filters the display filters, see displayFilters
	 */
	private String buildClusterGeoJson(double zoom, NodeDisplayFilters.Settings filters) {
		Map<Long, DisplayableGeoNode> clusterPois = new HashMap<>();
		List<String> features = new ArrayList<>();
		if (zoom < MapZoomLevels.AREA_MIN) {
			for (DisplayableGeoNode poi : visiblePois.values()) {
				// A route counts once, by its bottom.
				if (poi.geoNode instanceof RouteWay.Top) {
					continue;
				}
				// The start of a route relation goes with the route, as its pin does.
				if (!forceGhostPois && isGhost(poi.geoNode, filters)) {
					continue;
				}
				long markerId = markerId(poi.geoNode);
				clusterPois.put(markerId, poi);
				features.add("{\"type\":\"Feature\",\"properties\":{\"" + POI_ID_PROPERTY + "\":"
						+ markerId + "},\"geometry\":{\"type\":\"Point\",\"coordinates\":["
						+ poi.geoNode.decimalLongitude + "," + poi.geoNode.decimalLatitude + "]}}");
			}
		}
		pendingClusterPois = clusterPois;
		pendingClusterFiltered = filters != null && filters.hasFilters();
		return ClimbingGeometryBuilder.featureCollection(features);
	}

	private void renderClusters() {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}
		GeoJsonSource source = map.getStyle().getSourceAs(CLUSTER_SOURCE_ID);
		if (source != null) {
			source.setGeoJson(pendingClusterGeoJson);
			renderedClusterPois = pendingClusterPois;
		}
		Layer clusterLayer = map.getStyle().getLayer(CLUSTER_LAYER_ID);
		if (clusterLayer != null) {
			clusterLayer.setProperties(iconImage(pendingClusterFiltered
					? CLUSTER_FILTERED_IMAGE_ID : CLUSTER_IMAGE_ID));
		}
	}

	/**
	 * Lists what the tapped cluster holds, with zooming into it offered from the list. Where POIs
	 * open no dialog (the node editor), the tap zooms in straight away.
	 */
	private boolean onClusterClick(PointF screenPoint) {
		if (map.getCameraPosition().zoom >= MapZoomLevels.AREA_MIN || map.getStyle() == null) {
			return false;
		}
		List<Feature> clusters = map.queryRenderedFeatures(screenPoint, CLUSTER_LAYER_ID);
		if (clusters.isEmpty() || !(clusters.get(0).geometry() instanceof Point)) {
			return false;
		}
		Feature cluster = clusters.get(0);
		Runnable zoomIn = buildClusterZoomIn(cluster);
		List<DisplayableGeoNode> pois =
				forceGhostPois ? Collections.emptyList() : getClusterPois(cluster);
		if (pois.isEmpty()) {
			zoomIn.run();
		} else {
			ClusterDialogBuilder.showClusterDialog(parent, pois, zoomIn);
		}
		return true;
	}

	/**
	 * The zoom is worked out now: the cluster may be gone from the source by the time the user
	 * asks for it.
	 */
	private Runnable buildClusterZoomIn(Feature cluster) {
		Point center = (Point) cluster.geometry();
		double targetZoom = MapZoomLevels.AREA_MIN;
		GeoJsonSource source = map.getStyle().getSourceAs(CLUSTER_SOURCE_ID);
		if (source != null && cluster.hasProperty(CLUSTER_COUNT_PROPERTY)) {
			targetZoom = Math.min(source.getClusterExpansionZoom(cluster), targetZoom);
		}
		MapCoordinate target = new MapCoordinate(center.latitude(), center.longitude());
		double zoom = targetZoom;
		return () -> {
			setFollowObserver(false);
			moveCamera(target, zoom, currentBearing(), true);
		};
	}

	private List<DisplayableGeoNode> getClusterPois(Feature cluster) {
		List<Feature> leaves = Collections.singletonList(cluster);
		if (cluster.hasProperty(CLUSTER_COUNT_PROPERTY)) {
			GeoJsonSource source = map.getStyle().getSourceAs(CLUSTER_SOURCE_ID);
			if (source == null) {
				return Collections.emptyList();
			}
			leaves = source.getClusterLeaves(cluster,
					cluster.getNumberProperty(CLUSTER_COUNT_PROPERTY).longValue(), 0).features();
			if (leaves == null) {
				return Collections.emptyList();
			}
		}
		List<DisplayableGeoNode> result = new ArrayList<>();
		for (Feature leaf : leaves) {
			if (!leaf.hasProperty(POI_ID_PROPERTY)) {
				continue;
			}
			DisplayableGeoNode poi = renderedClusterPois.get(
					leaf.getNumberProperty(POI_ID_PROPERTY).longValue());
			if (poi != null) {
				result.add(poi);
			}
		}
		return result;
	}

	private void renderClimbingGeometry() {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}

		Style style = map.getStyle();
		registerHullLabelImages(style);
		renderedHullLabels.clear();
		for (ClimbingGeometryBuilder.GeometrySpec geometry : pendingHullLabels) {
			if (geometry.collection != null) {
				renderedHullLabels.put(geometry.key, geometry);
			}
		}
		GeoJsonSource hullSource = style.getSourceAs(HULL_SOURCE_ID);
		GeoJsonSource waySource = style.getSourceAs(WAY_SOURCE_ID);
		if (hullSource != null) {
			hullSource.setGeoJson(pendingHullGeoJson);
		}
		renderedHullLabelFeatures = pendingHullLabelFeatures;
		if (waySource != null) {
			waySource.setGeoJson(pendingWayGeoJson);
		}
	}

	private void registerHullLabelImages(Style style) {
		Set<String> usedImages = new HashSet<>();
		HashMap<String, Bitmap> newImages = new HashMap<>();
		for (ClimbingGeometryBuilder.GeometrySpec geometry : pendingHullLabels) {
			String imageId = geometry.getLabelImageId();
			usedImages.add(imageId);
			if (registeredHullLabelImages.add(imageId)) {
				// Drawn with the geometry, see prepareClimbingGeometry, unless the style lost
				// the image meanwhile.
				Bitmap bitmap = pendingHullLabelBitmaps.get(imageId);
				newImages.put(imageId,
						bitmap != null ? bitmap : createRelationLabelBitmap(geometry));
			}
		}
		addImages(style, newImages);
		renderedHullLabelImages = usedImages;
	}

	/**
	 * The crag and area relations showing their pin at the zoom, all of them, in the order they
	 * were loaded: the maps leave none out, as they do the pins of the POIs.
	 */
	static List<ClimbingGeometryBuilder.GeometrySpec> hullLabelsToShow(
			List<ClimbingGeometryBuilder.GeometrySpec> geometries, double zoom) {
		List<ClimbingGeometryBuilder.GeometrySpec> labels = new ArrayList<>();
		for (ClimbingGeometryBuilder.GeometrySpec geometry : geometries) {
			if (geometry.isLabelVisibleAt(zoom)) {
				labels.add(geometry);
			}
		}
		return labels;
	}

	private Bitmap createRelationLabelBitmap(
			ClimbingGeometryBuilder.GeometrySpec geometry) {
		DisplayableGeoNode relation =
				new DisplayableGeoNode(geometry.pin(geometry.labelCoordinate));
		// Faded out, as the pins the display filters leave out and those of the editors, see
		// isGhost and isHullGhost. The editors draw the crags and areas being edited over it.
		relation.setGhost(forceGhostPois || geometry.isFilteredOut());
		return bitmapFromDrawable(new PoiMarkerDrawable(parent, relation).getDrawable());
	}

	/**
	 * Draws the pins of the POIs in view and puts them on the map. Drawing them takes a while
	 * for a crag of many routes, so they are drawn off the UI thread, and go on the map all at
	 * once, see publishPoiFeatures. A newer call supersedes the pins being drawn.
	 */
	private void renderMarkers() {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}

		markerRenderGeneration++;
		final int generation = markerRenderGeneration;
		final List<DisplayableGeoNode> pois = getVisiblePoisToRender();
		// The pins already in the style are not drawn again.
		final Set<String> registeredImages = new HashSet<>(registeredPoiImages);
		updateObserverMarker();
		if (showTapMarker) {
			updateTapMarker();
		}
		if (markerTask != null) {
			markerTask.cancel();
		}
		markerTask = new UiRelatedTask<PreparedPins>() {
			@Override
			protected PreparedPins doWork() {
				PreparedPins prepared = new PreparedPins();
				NodeDisplayFilters.Settings filters = displayFilters();
				for (DisplayableGeoNode poi : pois) {
					if (isCanceled()) {
						break;
					}
					preparePoiFeature(poi, registeredImages, prepared, filters);
				}
				return prepared;
			}

			@Override
			protected void thenDoUiRelatedWork(PreparedPins prepared) {
				if (!isCanceled()) {
					publishPoiFeatures(generation, prepared);
				}
			}
		};
		Constants.MAP_EXECUTOR.execute(markerTask);
	}

	/**
	 * Every loaded POI whose pin shows at the zoom. The maps leave none out, as they do the crag
	 * and area pins: the route count limit of the settings, Configs.ConfigKey
	 * .maxNodesShowCountLimit, is the A.R. view's only.
	 */
	private List<DisplayableGeoNode> getVisiblePoisToRender() {
		double zoom = map.getCameraPosition().zoom;
		List<DisplayableGeoNode> pois = new ArrayList<>();
		Map<Long, Float> minZooms = loadedPoiMinZooms;
		for (DisplayableGeoNode poi : visiblePois.values()) {
			if (isPoiVisibleAtZoom(poi.geoNode, zoom, minZooms.get(markerId(poi.geoNode)))) {
				pois.add(poi);
			}
		}
		return pois;
	}

	/**
	 * Draws the pin of the POI, unless the style has it, and prepares its feature. Runs off the
	 * UI thread.
	 *
	 * @param registeredImages the pin images in the style when the drawing started
	 * @param filters          the display filters, see displayFilters
	 */
	private void preparePoiFeature(DisplayableGeoNode poi, Set<String> registeredImages,
	                               PreparedPins prepared, NodeDisplayFilters.Settings filters) {
		poi.setGhost(isGhost(poi.geoNode, filters));
		// The routes starting at a node with no pin of their own show the pin of one of them
		// there, with arrows to the others the display filters let through and a band of them
		// all around its head, the one shown under its pointer, see RouteStartPicks; faded out
		// once they let none through.
		RouteWay.Start start = null;
		DisplayableGeoNode startPin = null;
		RouteStartPicks.Shown shown = null;
		if (poi.geoNode instanceof RouteWay.Start) {
			start = (RouteWay.Start) poi.geoNode;
			shown = RouteStartPicks.shared().shown(start, route -> !isGhost(route, filters));
			startPin = RouteStartPins.pinOf(start, shown.index(),
					route -> isGhost(route, filters), loadedRouteNumbers);
		}
		String iconKey = startPin != null ? startIconKey(start, startPin, shown)
				: poiIconKey(poi);
		String imageId = poiImageId(poi, iconKey);
		if (!registeredImages.contains(imageId) && !prepared.newImages.containsKey(imageId)) {
			Bitmap bitmap = poiBitmaps.get(iconKey);
			if (bitmap == null) {
				Drawable drawable = startPin != null
						? RouteStartPins.getDrawable(parent, start, startPin, shown)
						: new PoiMarkerDrawable(parent, poi, PoiMarkerDrawable.PinShape.slim)
						.getDrawable();
				bitmap = bitmapFromDrawable(drawable);
				poiBitmaps.put(iconKey, bitmap);
			}
			prepared.newImages.put(imageId, bitmap);
		}
		prepared.imageIds.add(imageId);

		long markerId = markerId(poi.geoNode);
		prepared.pois.put(markerId, poi);
		prepared.features.add("{\"type\":\"Feature\",\"properties\":{\""
				+ POI_ID_PROPERTY + "\":" + markerId + ",\"" + ICON_PROPERTY
				+ "\":\"" + imageId + "\"},\"geometry\":{\"type\":\"Point\",\"coordinates\":["
				+ poi.geoNode.decimalLongitude + "," + poi.geoNode.decimalLatitude + "]}}");
	}

	/** Puts the prepared pins on the map, on the UI thread, unless newer ones are being drawn. */
	private void publishPoiFeatures(int generation, PreparedPins prepared) {
		if (generation != markerRenderGeneration || map == null || map.getStyle() == null) {
			return;
		}
		Style style = map.getStyle();
		GeoJsonSource source = style.getSourceAs(POI_SOURCE_ID);
		if (source == null) {
			return;
		}
		HashMap<String, Bitmap> newImages = new HashMap<>();
		for (Map.Entry<String, Bitmap> image : prepared.newImages.entrySet()) {
			if (registeredPoiImages.add(image.getKey())) {
				newImages.put(image.getKey(), image.getValue());
			}
		}
		addImages(style, newImages);
		List<String> features = new ArrayList<>(renderedHullLabelFeatures);
		features.addAll(prepared.features);
		source.setGeoJson(ClimbingGeometryBuilder.featureCollection(features));
		renderedPois.clear();
		renderedPois.putAll(prepared.pois);
		// The style keeps every image added to it, so the pins of everywhere the map has been
		// would pile up in it. Only the images the source no longer uses go, so the pins staying
		// are drawn without a break while the new features are laid out.
		pruneImages(registeredPoiImages, prepared.imageIds, style::removeImage);
		pruneImages(registeredHullLabelImages, renderedHullLabelImages, style::removeImage);
	}

	/** The pins drawn off the UI thread for the POI source, see renderMarkers. */
	private static final class PreparedPins {
		private final List<String> features = new ArrayList<>();
		// The POIs of the features, by marker ID.
		private final Map<Long, DisplayableGeoNode> pois = new HashMap<>();
		// The images the features use, and among them those the style lacked, drawn.
		private final Set<String> imageIds = new HashSet<>();
		private final Map<String, Bitmap> newImages = new HashMap<>();
	}

	/**
	 * Removes the registered images that are not used, and forgets them.
	 *
	 * @param remove removes an image from the style
	 */
	static void pruneImages(Set<String> registered, Set<String> used, Consumer<String> remove) {
		for (Iterator<String> images = registered.iterator(); images.hasNext(); ) {
			String imageId = images.next();
			if (!used.contains(imageId)) {
				remove.accept(imageId);
				images.remove();
			}
		}
	}

	/**
	 * Adds the pin images to the style, a few at a time. The style copies the pixels of all the
	 * images of a call onto the Java heap before it takes them, about 0.1 MB a pin: the pins of
	 * a view holding thousands, given in one call, fill the heap, and the app is out of memory.
	 * Given a few at a time, the copies of a call are let go before those of the next are made.
	 */
	private static void addImages(Style style, Map<String, Bitmap> images) {
		for (HashMap<String, Bitmap> batch
				: imageBatches(images, Bitmap::getByteCount, MAX_IMAGE_BATCH_BYTES)) {
			style.addImages(batch);
		}
	}

	/**
	 * The images in batches of at most the given bytes each, none empty. An image bigger than
	 * that goes alone.
	 *
	 * @param bytes the size of an image
	 */
	static <T> List<HashMap<String, T>> imageBatches(Map<String, T> images,
	                                                 ToLongFunction<T> bytes, long maxBytes) {
		List<HashMap<String, T>> batches = new ArrayList<>();
		HashMap<String, T> batch = new HashMap<>();
		long batchBytes = 0;
		for (Map.Entry<String, T> image : images.entrySet()) {
			long size = bytes.applyAsLong(image.getValue());
			if (!batch.isEmpty() && batchBytes + size > maxBytes) {
				batches.add(batch);
				batch = new HashMap<>();
				batchBytes = 0;
			}
			batch.put(image.getKey(), image.getValue());
			batchBytes += size;
		}
		if (!batch.isEmpty()) {
			batches.add(batch);
		}
		return batches;
	}

	/** A map holding at most the given number of entries, dropping the least recently used. */
	static <K, V> Map<K, V> lruCache(int maxSize) {
		return new LinkedHashMap<K, V>(16, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
				return size() > maxSize;
			}
		};
	}

	/**
	 * What the pin of a POI is drawn from, so that a pin is drawn again only when it changes. A
	 * route top has a pin of its own, which shows nothing of its node: only the grades of the
	 * routes ending there, one cell of its body each, whether it is the anchor between two
	 * pitches, which has another icon in its head, and whether it is faded.
	 */
	static String poiIconKey(DisplayableGeoNode poi) {
		if (poi.geoNode.isRouteTop()) {
			StringBuilder grades = new StringBuilder();
			for (int grade : RouteWay.Top.cellGrades(poi.geoNode)) {
				grades.append(grade).append(',');
			}
			return ROUTE_TOP_ICON_KEY + poi.getAlpha() + "|" + grades
					+ (RouteWay.Top.isPitchAnchor(poi.geoNode) ? "|pitch" : "");
		}
		StringBuilder styles = new StringBuilder();
		for (GeoNode.ClimbingStyle style : poi.geoNode.getPinStyles()) {
			styles.append(style.name()).append(',');
		}
		return poi.geoNode.osmID + "|" + poi.getAlpha() + "|" + poi.getRouteNumber()
				+ "|" + poi.geoNode.getName()
				+ "|" + poi.geoNode.getNodeType().name() + "|" + poi.geoNode.isRouteTop()
				+ "|" + styles
				+ "|" + poi.geoNode.getKey(ClimbingTags.KEY_ROUTES)
				+ "|" + poi.geoNode.routeCountFiltered
				+ "|" + ClimbingRouteCounter.pinGradesKey(poi.geoNode.pinGrades)
				+ "|" + poi.geoNode.getKey(ClimbingTags.KEY_LENGTH)
				+ "|" + poi.geoNode.getLevelId(ClimbingTags.KEY_GRADE_TAG);
	}

	/**
	 * What the pin of a start is drawn from, see RouteStartPins and poiIconKey.
	 */
	static String startIconKey(RouteWay.Start start, DisplayableGeoNode pin,
	                           RouteStartPicks.Shown shown) {
		// Where the band turns to, and the grades of its routes, which give the colours of its
		// cells, and with them the arrows.
		StringBuilder key = new StringBuilder("start")
				.append(poiIconKey(pin))
				.append('@').append(shown.position());
		for (int route : shown.band()) {
			key.append('|').append(start.pins.get(route)
					.getLevelId(ClimbingTags.KEY_GRADE_TAG));
		}
		return key.toString();
	}

	/**
	 * The style image of the pin of a POI. Each POI has its own, but the route tops, which share
	 * one for all those drawn alike, as the tops of the routes of one grade: a crag's routes
	 * have as many tops as starts, so many of the pin images of a view would be copies.
	 *
	 * @param iconKey what the pin is drawn from, see poiIconKey
	 */
	static String poiImageId(DisplayableGeoNode poi, String iconKey) {
		// The key of a top is short, and says all of how it is drawn.
		return poi.geoNode.isRouteTop() ? "ctw-poi-" + iconKey
				: "ctw-poi-" + poi.geoNode.osmID + "-"
				+ Integer.toUnsignedString(iconKey.hashCode());
	}

	/**
	 * Shows on the rim of the compass button how far off the compass may be, in every rotation
	 * mode, whenever the device tells.
	 */
	private void updateCompassAccuracyArc() {
		if (compassAccuracyArc != null) {
			compassAccuracyArc.setHalfWidthDegrees(
					headingAccuracyWedgeDegrees(lastHeadingAccuracyDegrees));
		}
	}

	/**
	 * Whether the observer's position is a real one, rather than the one made up until the first,
	 * see VirtualCamera.isRealPosition. Told from the position itself, as the A.R. view passes the
	 * made-up one on like any other.
	 */
	private boolean isObserverKnown() {
		return VirtualCamera.isRealPosition(observerLocation.getLatitude(),
				observerLocation.getLongitude());
	}

	/**
	 * Draws the observer where it is, turned to its heading, with the wedge of how far off the
	 * heading may be, once its position is known. The heading arrives at sensor rate, and every
	 * source update makes MapLibre parse, tile and lay the marker out again, so the marker is only
	 * sent once it would look different: moved, turned by HEADING_EPSILON_DEGREES, or with another
	 * wedge.
	 */
	private void updateObserverMarker() {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}
		if (!isObserverKnown()) {
			// Only emptied when it shows something, as the view cone, see updateViewCone.
			if (renderedObserverLocation != null) {
				GeoJsonSource source = map.getStyle().getSourceAs(OBSERVER_SOURCE_ID);
				if (source != null) {
					source.setGeoJson(EMPTY_FEATURE_COLLECTION);
				}
				renderedObserverLocation = null;
			}
			return;
		}
		String accuracyImage =
				Double.isNaN(lastSensorHeadingDegrees) ? null : getHeadingAccuracyImage();
		boolean changed = renderedObserverLocation == null
				|| renderedObserverLocation.getLatitude() != observerLocation.getLatitude()
				|| renderedObserverLocation.getLongitude() != observerLocation.getLongitude()
				|| headingChanged(renderedObserverHeadingDegrees, lastSensorHeadingDegrees)
				|| !Objects.equals(renderedObserverAccuracyImage, accuracyImage);
		if (!changed) {
			return;
		}

		String properties = "";
		if (!Double.isNaN(lastSensorHeadingDegrees)) {
			properties = "\"" + ROTATION_PROPERTY + "\":" + lastSensorHeadingDegrees;
			if (accuracyImage != null) {
				properties += ",\"" + HEADING_ACCURACY_IMAGE_PROPERTY + "\":\"" + accuracyImage
						+ "\"";
			}
		}
		updatePointSource(OBSERVER_SOURCE_ID, observerLocation, properties);
		renderedObserverLocation = observerLocation;
		renderedObserverHeadingDegrees = lastSensorHeadingDegrees;
		renderedObserverAccuracyImage = accuracyImage;
	}

	/**
	 * Whether a heading drawn differs visibly from the heading now, so that what shows it is
	 * drawn again: turned by HEADING_EPSILON_DEGREES or more, either way round. NaN is no heading
	 * at all, which shows differently from any heading, and the same as itself.
	 */
	static boolean headingChanged(double renderedDegrees, double degrees) {
		if (Double.isNaN(renderedDegrees) || Double.isNaN(degrees)) {
			return Double.isNaN(renderedDegrees) != Double.isNaN(degrees);
		}
		return Math.abs(GeoUtils.diffAngle(degrees, renderedDegrees)) >= HEADING_EPSILON_DEGREES;
	}

	/**
	 * Whether a map following the compass is turned to a heading: once it is
	 * CAMERA_BEARING_EPSILON_DEGREES or more from the bearing the camera has, either way round.
	 * Measured from the camera, not from the last reading, so a slow turn is not lost: it adds up
	 * until the map follows.
	 */
	static boolean cameraBearingChanged(double cameraBearingDegrees, double headingDegrees) {
		return Math.abs(GeoUtils.diffAngle(headingDegrees, cameraBearingDegrees))
				>= CAMERA_BEARING_EPSILON_DEGREES;
	}

	/**
	 * The image of the wedge showing how far off the heading may be, added to the style the first
	 * time it is needed, or null when the device does not tell.
	 */
	private String getHeadingAccuracyImage() {
		int halfWidth = headingAccuracyWedgeDegrees(lastHeadingAccuracyDegrees);
		if (halfWidth == 0 || !styleLoaded || map == null || map.getStyle() == null) {
			return null;
		}
		String imageId = HEADING_ACCURACY_IMAGE_PREFIX + halfWidth;
		if (registeredHeadingAccuracyImages.add(imageId)) {
			map.getStyle().addImage(imageId, createHeadingAccuracyBitmap(halfWidth));
		}
		return imageId;
	}

	/**
	 * How wide, either side of the heading, the wedge is for a heading accuracy: rounded up to a
	 * whole step, so the wedge never looks surer than the heading is, and at most a full circle.
	 * Zero when the accuracy is unknown. The compass accuracy indicators are rounded the same.
	 */
	public static int headingAccuracyWedgeDegrees(double accuracyDegrees) {
		if (Double.isNaN(accuracyDegrees) || accuracyDegrees <= 0) {
			return 0;
		}
		int steps = (int) Math.ceil(accuracyDegrees / HEADING_ACCURACY_STEP_DEGREES);
		return Math.min(180, steps * HEADING_ACCURACY_STEP_DEGREES);
	}

	/**
	 * A wedge pointing up from the centre of the image, fading out towards its edge like the beam
	 * of a torch. The layer turns it to the heading.
	 */
	private Bitmap createHeadingAccuracyBitmap(int halfWidthDegrees) {
		float radius =
				HEADING_ACCURACY_RADIUS_DP * parent.getResources().getDisplayMetrics().density;
		int size = (int) Math.ceil(2 * radius);
		Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setShader(new RadialGradient(size / 2f, size / 2f, radius, HEADING_ACCURACY_COLOR,
				HEADING_ACCURACY_COLOR & 0x00ffffff, Shader.TileMode.CLAMP));
		// Arcs are measured clockwise from the right, so up is at -90 degrees.
		new Canvas(bitmap).drawArc(new RectF(0, 0, size, size), -90 - halfWidthDegrees,
				2 * halfWidthDegrees, true, paint);
		return bitmap;
	}

	private void updateTapMarker() {
		updatePointSource(TAP_SOURCE_ID, tapLocation);
	}

	private void updateViewCone() {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}
		GeoJsonSource coneSource = map.getStyle().getSourceAs(VIEW_CONE_SOURCE_ID);
		GeoJsonSource rangeSource = map.getStyle().getSourceAs(VIEW_RANGE_SOURCE_ID);
		if (coneSource == null || rangeSource == null) {
			return;
		}

		if (viewConeFieldOfViewDegrees <= 0 || viewConeRangeMeters <= 0 || !isObserverKnown()) {
			// This runs at sensor rate even without a cone, and every source update makes the map
			// redraw, so the sources are only emptied when they show something.
			if (renderedViewConeCenter != null) {
				coneSource.setGeoJson(EMPTY_FEATURE_COLLECTION);
				rangeSource.setGeoJson(EMPTY_FEATURE_COLLECTION);
				renderedViewConeCenter = null;
				renderedViewConeHeadingDegrees = Double.NaN;
			}
			return;
		}

		// The heading arrives at sensor rate, so the shapes are only rebuilt once the observer
		// actually turned or moved far enough for the difference to be visible.
		boolean shapeChanged = renderedViewConeCenter == null
				|| renderedViewConeCenter.getLatitude() != observerLocation.getLatitude()
				|| renderedViewConeCenter.getLongitude() != observerLocation.getLongitude()
				|| renderedViewConeRangeMeters != viewConeRangeMeters;
		boolean coneChanged = shapeChanged
				|| renderedViewConeFieldOfViewDegrees != viewConeFieldOfViewDegrees
				|| headingChanged(renderedViewConeHeadingDegrees, lastSensorHeadingDegrees);

		if (coneChanged) {
			coneSource.setGeoJson(Double.isNaN(lastSensorHeadingDegrees)
					? EMPTY_FEATURE_COLLECTION : buildViewConeGeoJson());
			renderedViewConeHeadingDegrees = lastSensorHeadingDegrees;
		}
		if (shapeChanged) {
			rangeSource.setGeoJson(buildViewRangeGeoJson());
		}
		renderedViewConeCenter = observerLocation;
		renderedViewConeFieldOfViewDegrees = viewConeFieldOfViewDegrees;
		renderedViewConeRangeMeters = viewConeRangeMeters;
	}

	private String buildViewConeGeoJson() {
		double fieldOfView = Math.min(viewConeFieldOfViewDegrees, 360);
		double startBearing = lastSensorHeadingDegrees - (fieldOfView / 2.0);
		StringBuilder ring = new StringBuilder();
		appendObserverOffset(ring, 0, 0);
		for (int segment = 0; segment <= VIEW_CONE_ARC_SEGMENTS; segment++) {
			appendObserverOffset(ring,
					startBearing + (fieldOfView * segment / VIEW_CONE_ARC_SEGMENTS),
					viewConeRangeMeters);
		}
		appendObserverOffset(ring, 0, 0);
		return ClimbingGeometryBuilder.featureCollection(Collections.singletonList(
				"{\"type\":\"Feature\",\"properties\":{},"
						+ "\"geometry\":{\"type\":\"Polygon\",\"coordinates\":[[" + ring +
						"]]}}"));
	}

	private String buildViewRangeGeoJson() {
		StringBuilder ring = new StringBuilder();
		for (int segment = 0; segment <= VIEW_RANGE_CIRCLE_SEGMENTS; segment++) {
			appendObserverOffset(ring, 360.0 * segment / VIEW_RANGE_CIRCLE_SEGMENTS,
					viewConeRangeMeters);
		}
		return ClimbingGeometryBuilder.featureCollection(Collections.singletonList(
				"{\"type\":\"Feature\",\"properties\":{},"
						+ "\"geometry\":{\"type\":\"LineString\",\"coordinates\":[" + ring +
						"]}}"));
	}

	/**
	 * Appends the coordinate found by walking the given distance from the observer along the given
	 * compass bearing (0 is north, growing clockwise).
	 */
	private void appendObserverOffset(StringBuilder coordinates, double bearingDegrees,
	                                  double distanceMeters) {
		double bearing = Math.toRadians(bearingDegrees);
		Vector2d offset = GeoUtils.latLongOffset(observerLocation.getLatitude(),
				new Vector2d(distanceMeters * Math.sin(bearing),
						distanceMeters * Math.cos(bearing)));
		if (coordinates.length() > 0) {
			coordinates.append(',');
		}
		coordinates.append('[')
				.append(observerLocation.getLongitude() + offset.x).append(',')
				.append(observerLocation.getLatitude() + offset.y).append(']');
	}

	private void updatePointSource(String sourceId, MapCoordinate coordinate) {
		updatePointSource(sourceId, coordinate, "");
	}

	private void updatePointSource(String sourceId, MapCoordinate coordinate, String properties) {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}
		GeoJsonSource source = map.getStyle().getSourceAs(sourceId);
		if (source != null) {
			source.setGeoJson("{\"type\":\"FeatureCollection\"," +
					"\"features\":[{\"type\":\"Feature\","
					+ "\"properties\":{" + properties +
					"},\"geometry\":{\"type\":\"Point\",\"coordinates\":["
					+ coordinate.getLongitude() + "," + coordinate.getLatitude() + "]}}]}");
		}
	}

	private Bitmap bitmapFromDrawable(int drawableId) {
		return bitmapFromDrawable(
				ResourcesCompat.getDrawable(parent.getResources(), drawableId, null));
	}

	private Bitmap bitmapFromDrawable(Drawable drawable) {
		Bitmap bitmap =
				Bitmap.createBitmap(drawable.getIntrinsicWidth(), drawable.getIntrinsicHeight(),
						Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(bitmap);
		drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
		drawable.draw(canvas);
		return bitmap;
	}

	public void setMapAutoFollow(boolean enabled) {
		setFollowObserver(enabled);
	}

	public void setOnMapClickListener(OnMapClickListener listener) {
		onMapClickListener = listener;
	}

	public void setOnTouchListener(View.OnTouchListener listener) {
		mapView.setOnTouchListener(listener);
	}

	/** Pins tapped on the map go to the listener instead of opening their info dialog. */
	public void setOnPoiClickListener(OnPoiClickListener listener) {
		onPoiClickListener = listener;
	}

	/** Way and relation labels tapped on the map go to the listener instead of their dialog. */
	public void setOnCollectionClickListener(OnCollectionClickListener listener) {
		onCollectionClickListener = listener;
	}

	/**
	 * Told whether the map turns with the compass, at once and then each time that changes, so
	 * that the compass can be read faster while it does.
	 */
	public void setOnFollowCompassChangeListener(OnFollowCompassChangeListener listener) {
		onFollowCompassChangeListener = listener;
		listener.onFollowCompassChange(rotationMode == RotationMode.AUTO);
	}

	public void setEditMarker(DisplayableGeoNode poi) {
		setEditMarkers(Collections.singletonList(poi));
	}

	/**
	 * Marks what is being edited: drawn solid, above the other pins, at every zoom. The editors
	 * show the rest faded out, as the map shows it elsewhere, by zoom. A crag or area goes where
	 * the map puts its pin, see editMarkerLocation, and keeps its hull solid.
	 */
	public void setEditMarkers(List<DisplayableGeoNode> pois) {
		editMarkerPois = new ArrayList<>(pois);
		Set<String> edited = new HashSet<>();
		for (DisplayableGeoNode poi : editMarkerPois) {
			if (!isNode(poi.geoNode)) {
				edited.add(ClimbingGeometryBuilder.collectionKey(poi.geoNode));
			}
		}
		renderEditMarkers();
		if (!edited.equals(editedCollections)) {
			editedCollections = edited;
			// Their hulls and lines keep their colours. While a task draws them, they are drawn
			// again once it is done, see onDataPrepared; before the data is loaded, as they come.
			if (styleLoaded && map != null && dataLoaded && !dataTaskRunning) {
				redrawLoadedForZoom();
			}
		}
	}

	/** Draws the pins of the edit markers, and puts them on the map. */
	private void renderEditMarkers() {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}
		Style style = map.getStyle();
		for (int index = 0; index < editMarkerImageCount; index++) {
			style.removeImage(EDIT_IMAGE_ID + "-" + index);
		}
		for (int index = 0; index < editMarkerPois.size(); index++) {
			Drawable drawable = new PoiMarkerDrawable(parent, editMarkerPois.get(index),
					PoiMarkerDrawable.PinShape.slim).getDrawable();
			style.addImage(EDIT_IMAGE_ID + "-" + index, bitmapFromDrawable(drawable));
		}
		editMarkerImageCount = editMarkerPois.size();
		publishEditMarkers();
	}

	/** Puts the edit markers on the map, where they go, see editMarkerLocation. */
	private void publishEditMarkers() {
		if (!styleLoaded || map == null || map.getStyle() == null) {
			return;
		}
		GeoJsonSource source = map.getStyle().getSourceAs(EDIT_SOURCE_ID);
		if (source == null) {
			return;
		}
		List<String> features = new ArrayList<>();
		for (int index = 0; index < editMarkerPois.size(); index++) {
			MapCoordinate location =
					editMarkerLocation(editMarkerPois.get(index).geoNode, drawnHulls);
			features.add("{\"type\":\"Feature\",\"properties\":{\"" + ICON_PROPERTY + "\":\""
					+ EDIT_IMAGE_ID + "-" + index
					+ "\"},\"geometry\":{\"type\":\"Point\",\"coordinates\":["
					+ location.getLongitude() + "," + location.getLatitude() + "]}}");
		}
		source.setGeoJson(ClimbingGeometryBuilder.featureCollection(features));
	}

	/**
	 * Where the pin of an element edited goes: a crag or area in the middle of its hull once
	 * that is loaded, as the map puts its pin, so that the faded pin of the map is under it and
	 * a tap on it is one on that pin; anything else where it is.
	 *
	 * @param hulls the loaded hulls of the crags and areas, see hullsByCollection
	 */
	static MapCoordinate editMarkerLocation(GeoNode pin,
	                                        Map<String, ClimbingGeometryBuilder.GeometrySpec> hulls) {
		ClimbingGeometryBuilder.GeometrySpec hull = isNode(pin) ? null
				: hulls.get(ClimbingGeometryBuilder.collectionKey(pin));
		return hull != null && hull.labelCoordinate != null ? hull.labelCoordinate
				: new MapCoordinate(pin.decimalLatitude, pin.decimalLongitude);
	}

	/** The hulls among the geometries, by ClimbingGeometryBuilder.collectionKey. */
	static Map<String, ClimbingGeometryBuilder.GeometrySpec> hullsByCollection(
			List<ClimbingGeometryBuilder.GeometrySpec> geometries) {
		Map<String, ClimbingGeometryBuilder.GeometrySpec> result = new HashMap<>();
		for (ClimbingGeometryBuilder.GeometrySpec geometry : geometries) {
			if (geometry.polygon && geometry.collection != null) {
				result.put(ClimbingGeometryBuilder.collectionKey(geometry.collection), geometry);
			}
		}
		return result;
	}

	/**
	 * Whether the camera stays on the observer: while following, once the observer's position is a
	 * real one, see isObserverKnown. Until then the map stays where it is, rather than go to a
	 * made-up place, and centers on the first real position, see onLocationChange.
	 */
	static boolean staysOnObserver(boolean followObserver, MapCoordinate observer) {
		return followObserver && VirtualCamera.isRealPosition(observer.getLatitude(),
				observer.getLongitude());
	}

	private void setFollowObserver(boolean enabled) {
		followObserver = enabled;
		session.followObserver = enabled;
		if (staysOnObserver(enabled, observerLocation)) {
			// Recentering is a button move: once the camera settles, the data is loaded if the
			// view left the loaded area, see refreshForView.
			if (map == null) {
				centerOnObserver();
			} else {
				animateFromButton(CameraUpdateFactory.newLatLng(toLatLng(observerLocation)));
			}
		}
		updateLocationButton();
	}

	/**
	 * Any camera move cancels a running animation, and the sensors move the camera many times a
	 * second (the AR view rotates and recenters it continuously), so the sensor driven updates
	 * hold off until a zoom or recentering started from a button has finished.
	 */
	private void animateFromButton(CameraUpdate update) {
		if (map == null) {
			return;
		}
		buttonAnimation = new MapLibreMap.CancelableCallback() {
			@Override
			public void onCancel() {
				onFinish();
			}

			@Override
			public void onFinish() {
				// A newer button press replaces this animation and keeps its own hold.
				if (buttonAnimation == this) {
					buttonAnimation = null;
				}
			}
		};
		map.animateCamera(update, buttonAnimation);
	}

	/**
	 * Tilts a flat map all the way, and flattens a tilted one.
	 */
	private void toggleTiltFromButton() {
		if (map == null) {
			return;
		}
		double tilt = map.getCameraPosition().tilt > 0 ? 0 : map.getMaxPitch();
		animateFromButton(CameraUpdateFactory.tiltTo(tilt));
	}

	private void toggleSlopeOverlayFromButton() {
		boolean shown = !configs.getBoolean(Configs.ConfigKey.showSlopeOverlay);
		configs.setBoolean(Configs.ConfigKey.showSlopeOverlay, shown);
		if (slopeOverlay != null && shown) {
			slopeOverlay.tellIfCoarse();
		}
		applySlopeOverlaySetting();
	}

	/**
	 * Shows the slope overlay, or not, as the setting says, and so does its button. The editors
	 * share the setting, and one may open over another.
	 */
	private void applySlopeOverlaySetting() {
		if (slopeOverlay == null) {
			return;
		}
		boolean shown = configs.getBoolean(Configs.ConfigKey.showSlopeOverlay);
		slopeOverlay.setShown(shown);
		ImageView button = container.findViewById(R.id.mapSlopeOverlayButton);
		if (button != null) {
			if (shown) {
				button.clearColorFilter();
			} else {
				button.setColorFilter(BUTTON_OFF_TINT);
			}
		}
	}

	private void centerOnObserver() {
		if (map == null) {
			// Without a camera yet, the default one already starts on the observer.
			if (session.camera != null) {
				session.camera = new MapCameraState(observerLocation, session.camera.getZoom(),
						session.camera.getBearing(), session.camera.getTilt());
			}
			return;
		}
		// Following eases the camera over at its zoom. Flying there (animateCamera) zooms out on
		// the way, and as the sensors move the camera again many times a second, the next move
		// starts from that zoom and keeps it: after a long move, the map stays zoomed out. Out of
		// view, such as on the first GPS fix far from the last known location, the camera jumps
		// rather than sweep across the map.
		CameraPosition camera = map.getCameraPosition();
		LatLng target = toLatLng(observerLocation);
		CameraUpdate update = CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder()
				.target(target)
				.zoom(camera.zoom)
				.bearing(camera.bearing)
				.build());
		if (map.getProjection().getVisibleRegion().latLngBounds.contains(target)) {
			map.easeCamera(update);
		} else {
			map.moveCamera(update);
		}
	}

	private double currentBearing() {
		return map == null ? 0 : map.getCameraPosition().bearing;
	}

	private void rotateCamera(double bearing) {
		if (map == null) {
			return;
		}
		CameraPosition camera = map.getCameraPosition();
		// Each rotation cancels the animation recentering on the observer, so while following,
		// rotate around the observer instead of leaving the map behind.
		MapCoordinate target = staysOnObserver(followObserver, observerLocation)
				? observerLocation : fromLatLng(camera.target);
		moveCamera(target, camera.zoom, bearing, false);
	}

	private void moveCamera(MapCoordinate target, double zoom, double bearing, boolean animate) {
		moveCamera(target, zoom, bearing, Double.NaN, animate);
	}

	/**
	 * @param tilt the tilt to give the map, in degrees, NaN to keep its own
	 */
	private void moveCamera(MapCoordinate target, double zoom, double bearing, double tilt,
	                        boolean animate) {
		if (map == null) {
			return;
		}

		CameraPosition.Builder camera = new CameraPosition.Builder()
				.target(toLatLng(target))
				.zoom(zoom)
				.bearing(bearing);
		if (!Double.isNaN(tilt)) {
			camera.tilt(tilt);
		}
		CameraUpdate update = CameraUpdateFactory.newCameraPosition(camera.build());
		if (animate) {
			map.animateCamera(update);
		} else {
			map.moveCamera(update);
		}
	}

	/**
	 * Puts the camera back, at the tilt kept for the map on the terrain or off it if it keeps one,
	 * see Profile.tilt3dKey: the other maps keep the tilt they have, flat as they open.
	 */
	private void applyCamera(MapCameraState camera, boolean animate) {
		moveCamera(camera.getCenter(), camera.getZoom(), camera.getBearing(), storedTilt(),
				animate);
	}

	private void saveCamera() {
		if (map == null || !styleLoaded) {
			return;
		}
		CameraPosition camera = map.getCameraPosition();
		session.camera = new MapCameraState(fromLatLng(camera.target), camera.zoom, camera.bearing,
				camera.tilt);
		Configs.ConfigKey tiltKey = tiltKey();
		if (tiltKey != null && configs.getFloat(tiltKey) != (float) camera.tilt) {
			configs.setFloat(tiltKey, (float) camera.tilt);
		}
	}

	/**
	 * @return the tilt kept for the map on the 3D terrain or off it, as it is now, across app
	 * restarts, NaN for a map keeping none, see {@link Profile#tilt3dKey}
	 */
	private double storedTilt() {
		Configs.ConfigKey tiltKey = tiltKey();
		return tiltKey != null ? configs.getFloat(tiltKey) : Double.NaN;
	}

	/**
	 * @return the tilt the map opens at: the one kept for it, see storedTilt, or flat
	 */
	private double openingTilt() {
		double tilt = storedTilt();
		return Double.isNaN(tilt) ? 0 : tilt;
	}

	/**
	 * @return the setting keeping the map's tilt on the 3D terrain or off it, as it is now, null
	 * for a map keeping none
	 */
	private Configs.ConfigKey tiltKey() {
		return terrain3d ? tilt3dKey : tilt2dKey;
	}

	private void updateLocationButton() {
		ImageView button = container.findViewById(R.id.mapCenterOnGpsButton);
		if (button != null) {
			if (followObserver) {
				button.clearColorFilter();
			} else {
				button.setColorFilter(BUTTON_OFF_TINT);
			}
		}
	}

	private void updateCompassButton() {
		ImageView button = container.findViewById(R.id.compassButton);
		if (button == null) {
			return;
		}
		int dial = rotationMode == RotationMode.USER ? R.drawable.ic_compass_user_dial :
				R.drawable.ic_compass_dial;
		compassBlur.setIcon(ResourcesCompat.getDrawable(parent.getResources(), dial, null),
				ResourcesCompat.getDrawable(parent.getResources(), R.drawable.ic_compass_needle,
						null));
		if (rotationMode == RotationMode.STATIC) {
			button.setRotation(0);
		} else if (rotationMode == RotationMode.USER && map != null) {
			button.setRotation(-(float) map.getCameraPosition().bearing);
		}
	}

	private void setLoading(boolean visible) {
		if (loadingIndicator != null) {
			loadingIndicator.setVisibility(visible ? View.VISIBLE : View.GONE);
		}
	}

	public void onStart() {
		mapView.onStart();
	}

	public void onResume() {
		MapDataConnection.onResume(parent);
		mapView.onResume();
		// Another map of the same setting may have turned the 3D terrain on or off meanwhile, as
		// the node editor's over the map's. Before the style, which loads by it.
		boolean terrainSetting = configs.getBoolean(terrainKey);
		if (terrainSetting != terrain3d) {
			applyTerrain3d(terrainSetting, false);
		}
		reloadStyleIfChanged();
		applySlopeOverlaySetting();
	}

	public void onPause() {
		saveCamera();
		mapView.onPause();
		MapDataConnection.onPause(parent);
	}

	public void onStop() {
		mapView.onStop();
	}

	public void onLowMemory() {
		mapView.onLowMemory();
	}

	/**
	 * Leaves the widget without a map, for good: nothing is drawn or moved from here on. The
	 * tasks still queued or running are cancelled, so that they give the map thread, which every
	 * map shares, to the next screen's map, and draw nothing on this one: a cancelled task that
	 * has not started does no work, one that has stops at its next step, and neither comes back
	 * to the UI thread, see UiRelatedTask.
	 */
	public void onDestroy() {
		DownloadService.removeListener(downloads);
		Bookmarks.removeListener(bookmarksChanged);
		RouteStartPicks.shared().removeListener(startPicked);
		if (slopeOverlay != null) {
			slopeOverlay.onDestroy();
		}
		destroyed = true;
		loadingMessage.hide();
		map = null;
		styleLoaded = false;
		if (updateTask != null) {
			updateTask.cancel();
		}
		if (markerTask != null) {
			markerTask.cancel();
		}
		if (routeWayTask != null) {
			routeWayTask.cancel();
		}
		mapView.onDestroy();
	}

	public void onSaveInstanceState(@NonNull Bundle outState) {
		mapView.onSaveInstanceState(outState);
	}

	private enum RotationMode {
		STATIC, AUTO, USER
	}

	/**
	 * Which map a widget is. Each profile remembers its camera, GPS following and rotation for the
	 * running session, starting from its own defaults when the app starts. Whether the map stands
	 * on the 3D terrain is kept across app restarts, by the A.R. minimap for itself and by the
	 * other maps for all of them. The A.R. minimap also keeps its tilt, on the terrain and off it;
	 * the other maps open flat. The style picked is kept across app restarts too: one for the
	 * editors, one for all the other maps.
	 */
	public enum Profile {
		/**
		 * The AR minimap: fits the AR range, follows the GPS and turns with the compass. As every
		 * map has the terrain the AR view places POIs on, for its 3D terrain, it credits it, see
		 * addTerrainSource.
		 */
		AR_MINIMAP(true, RotationMode.AUTO, false, Configs.ConfigKey.mapStyleId,
				Configs.ConfigKey.arMinimap3dTerrain, Configs.ConfigKey.arMinimap3dTilt,
				Configs.ConfigKey.arMinimap2dTilt),
		/**
		 * The node and relation editors: stays on what is being edited instead of following the
		 * GPS, can show the slopes and cliffs of the ground, to map by, and keeps a style of its
		 * own.
		 */
		NODE_EDITOR(false, RotationMode.STATIC, true, Configs.ConfigKey.editorMapStyleId,
				Configs.ConfigKey.map3dTerrain, null, null),
		/** Every other map. */
		DEFAULT(true, RotationMode.STATIC, false, Configs.ConfigKey.mapStyleId,
				Configs.ConfigKey.map3dTerrain, null, null);

		private final boolean followObserver;
		private final RotationMode rotationMode;
		// Whether the map can colour the ground by its slope and outline its cliffs, see
		// SlopeOverlay, as Configs.ConfigKey.showSlopeOverlay says.
		private final boolean slopeOverlay;
		// The setting keeping the map's style, which the layer button changes. The editors' is
		// null until they pick one, see getSelectedStyle.
		private final Configs.ConfigKey styleKey;
		// The setting saying whether the map stands on the 3D terrain, see setTerrain3d.
		private final Configs.ConfigKey terrainKey;
		// The settings keeping the map's tilt on the 3D terrain and off it, which it opens at and
		// goes back to as the terrain is turned on and off, see saveCamera; null for a map that
		// opens flat and keeps its tilt as the terrain is turned on and off.
		private final Configs.ConfigKey tilt3dKey;
		private final Configs.ConfigKey tilt2dKey;

		Profile(boolean followObserver, RotationMode rotationMode, boolean slopeOverlay,
		        Configs.ConfigKey styleKey, Configs.ConfigKey terrainKey,
		        Configs.ConfigKey tilt3dKey, Configs.ConfigKey tilt2dKey) {
			this.followObserver = followObserver;
			this.rotationMode = rotationMode;
			this.slopeOverlay = slopeOverlay;
			this.styleKey = styleKey;
			this.terrainKey = terrainKey;
			this.tilt3dKey = tilt3dKey;
			this.tilt2dKey = tilt2dKey;
		}
	}

	private static final class SessionState {
		// Null until the map first settles; the profile's default camera is used until then.
		private MapCameraState camera;
		private boolean followObserver;
		private RotationMode rotationMode;

		private SessionState(Profile profile) {
			followObserver = profile.followObserver;
			rotationMode = profile.rotationMode;
		}
	}

	public interface OnMapClickListener {
		void onMapClick(MapCoordinate coordinate);
	}

	public interface OnPoiClickListener {
		void onPoiClick(DisplayableGeoNode poi);
	}

	public interface OnCollectionClickListener {
		void onCollectionClick(OsmCollectionEntity collection);
	}

	public interface OnFollowCompassChangeListener {
		void onFollowCompassChange(boolean followsCompass);
	}
}

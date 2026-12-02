package com.climbtheworld.app.activities;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.Spinner;

import androidx.activity.OnBackPressedCallback;

import com.climbtheworld.app.R;
import com.climbtheworld.app.augmentedreality.ArCoreFeatures;
import com.climbtheworld.app.augmentedreality.placement.ArPlacement;
import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.editor.ArtificialTags;
import com.climbtheworld.app.map.editor.ContactTags;
import com.climbtheworld.app.map.editor.CragTags;
import com.climbtheworld.app.map.editor.EditSnapshot;
import com.climbtheworld.app.map.editor.GeneralTags;
import com.climbtheworld.app.map.editor.LocationTags;
import com.climbtheworld.app.map.editor.NameTags;
import com.climbtheworld.app.map.editor.ITags;
import com.climbtheworld.app.map.editor.ITagsEvents;
import com.climbtheworld.app.map.editor.OtherTags;
import com.climbtheworld.app.map.editor.ParentMembership;
import com.climbtheworld.app.map.editor.RouteTags;
import com.climbtheworld.app.map.editor.SpinnerMarkerArrayAdapter;
import com.climbtheworld.app.map.model.MapBounds;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.widget.MapLibreMapWidget;
import com.climbtheworld.app.map.widget.climbing.ClimbingGeometryBuilder;
import com.climbtheworld.app.sensors.location.DeviceLocationManager;
import com.climbtheworld.app.sensors.orientation.OrientationManager;
import com.climbtheworld.app.sensors.pressure.Barometer;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.AppDatabase;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.storage.edit.ElementNotStoredException;
import com.climbtheworld.app.storage.edit.FormChanges;
import com.climbtheworld.app.storage.edit.OsmEditStore;
import com.climbtheworld.app.storage.services.DownloadService;
import com.climbtheworld.app.storage.upload.OsmElements;
import com.climbtheworld.app.utils.Globals;
import com.climbtheworld.app.utils.Vector4d;
import com.climbtheworld.app.utils.constants.Constants;
import com.climbtheworld.app.utils.views.EdgeToEdge;
import com.climbtheworld.app.utils.views.EditorMapSizer;
import com.climbtheworld.app.utils.views.SpinnerUtils;
import com.climbtheworld.app.utils.views.dialogs.DialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.json.JSONException;
import org.json.JSONObject;
import org.maplibre.android.MapLibre;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import needle.UiRelatedTask;

public class EditNodeActivity extends MapWidgetActivity implements ITagsEvents {
	private GeoNode editNode;
	/** The node before the form changed it: as loaded, or as the advanced editor left it. */
	private JSONObject originalJson;
	/** What the form writes when nothing was changed in it; see FormChanges. */
	private JSONObject untouchedJson;
	/**
	 * What saving gave once the node was in the form, before the user changed anything; null if
	 * the form could not be read then. See isEdited.
	 */
	private EditSnapshot loadedEdits;
	private ParentMembership cragMembership;
	/**
	 * Whether a save or a delete is being written: until the screen closes, or the form has the next
	 * node after "Save and add another". See busy.
	 */
	private boolean writing;
	/**
	 * Whether a crag's editor was opened and has not come back yet: what the user does there is
	 * part of this edit. See busy.
	 */
	private boolean cragEditorOpen;
	/**
	 * DownloadService.importCount from before the node and its crags were read: a download written
	 * since then replaced what the form started from. See refusedForDownload.
	 */
	private long loadedImportCount;
	/**
	 * Whether the node can't be saved without a name: a new one, or one that had a name. Nodes
	 * mapped without one, such as most route tops, still save as they are.
	 */
	private boolean nameRequired;
	private OsmEntity.EntityClimbingType[] nodeTypes;
	private ArPlacement arPlacement;
	private DeviceLocationManager deviceLocationManager;
	// Steadies the GPS altitude the A.R. placement goes by, as in the A.R. view.
	private Barometer barometer;
	private OrientationManager orientationManager;
	private Spinner dropdownType;
	// The name's section, right after the type.
	private ViewGroup containerName;
	// The position's section, then the sections of the node's type.
	private ViewGroup containerTags;
	// What is left of the general tags, after the crags.
	private ViewGroup containerGeneral;
	private NameTags nameTags;
	private LocationTags locationTags;
	private ITags routeTags;

	private final Map<OsmEntity.EntityClimbingType, List<ITags>> nodeTypesTags = new HashMap<>();
	private final List<ITags> allTagsHandlers = new ArrayList<>();

	private Intent intent;
	private long editNodeID;

	/**
	 * A boolean extra: whether to open on the A.R. placement rather than the map, as from the A.R.
	 * view, which hands ARCore's world over for it; see ArPlacement.show.
	 */
	public static final String EXTRA_AR_PLACEMENT = "arPlacement";
	private final static int locationUpdate = 5000;
	private static final int REQUEST_ADVANCED_EDITOR = 0;
	private static final int REQUEST_CRAG_EDITOR = 1;
	public static final double MAP_EDIT_ZOOM_LEVEL = 18;
	// The zoom the map opens at: MAP_EDIT_ZOOM_LEVEL, or closer in for a node of a crag whose
	// pins only show from there, see PinZoomWindows, so that the node is among its neighbours.
	private volatile double mapEditZoom = MAP_EDIT_ZOOM_LEVEL;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		// A download rewrites the elements an edit starts from; nothing is set up, see onDestroy.
		if (DownloadService.isActive()) {
			DialogBuilder.toastOnMainThread(this, getString(R.string.edit_blocked_by_download));
			finish();
			return;
		}
		// Before the node is read, so that any download written after that changes it.
		loadedImportCount = DownloadService.importCount();
		// Back leaves as Cancel does. Before the A.R. placement adds its own: the one added last
		// goes first, so that back still ends an alignment there rather than asking to leave.
		getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
			@Override
			public void handleOnBackPressed() {
				leave();
			}
		});
		MapLibre.getInstance(this);
		setContentView(R.layout.activity_edit_node);

		EdgeToEdge.padForSystemBars(findViewById(R.id.main));

		intent = getIntent();
		editNodeID = intent.getLongExtra("poiID", 0);

		doDatabaseWork(editNodeID);

		this.dropdownType = findViewById(R.id.spinnerNodeType);
		containerName = findViewById(R.id.containerName);
		containerTags = findViewById(R.id.containerTags);
		containerGeneral = findViewById(R.id.containerGeneral);

		EditorMapSizer.sizeOnFirstLayout(findViewById(R.id.geoNodeEditView), findViewById(R.id.mapViewContainer));
		mapWidget = new MapLibreMapWidget(this, findViewById(R.id.mapViewContainer),
				savedInstanceState, MapLibreMapWidget.Profile.NODE_EDITOR, true, false);
		mapWidget.setMapAutoFollow(false);
		mapWidget.setOnMapClickListener(coordinate -> {
			moveNode(coordinate.getLatitude(), coordinate.getLongitude());
			// Where the node now is in the A.R. is not known.
			arPlacement.clearPin();
		});
		arPlacement = ArCoreFeatures.placement(this, findViewById(R.id.mapViewContainer),
				(latitude, longitude) -> {
					if (editNode == null) {
						return;
					}
					moveNode(latitude, longitude);
					// To find the node there when going back to the map.
					mapWidget.centerOnLocation(new MapCoordinate(latitude, longitude,
							editNode.elevationMeters), mapEditZoom);
				});
		arPlacement.restore(savedInstanceState);
		// Opened from the A.R. view; made again, it goes by what it showed.
		if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_AR_PLACEMENT, false)) {
			arPlacement.show();
		}
		mapWidget.setOnTouchListener(EditorMapSizer.holdScrollWhileTouched());

		buildPopupMenu();

		//location
		deviceLocationManager = new DeviceLocationManager(this, locationUpdate);
		barometer = new Barometer(this);

		orientationManager = new OrientationManager(this, SensorManager.SENSOR_DELAY_NORMAL);
		mapWidget.setOnFollowCompassChangeListener(orientationManager::setFastUpdates);
	}

	private void doDatabaseWork(final long poiId) {
		Constants.DB_EXECUTOR
				.execute(screenLoads.add(new UiRelatedTask<GeoNode>() {
					@Override
					protected GeoNode doWork() {
						if (poiId == 0) {
							OsmNode newNode = new OsmEditStore(EditNodeActivity.this).newNode(
									intent.getDoubleExtra("poiLat", Globals.virtualCamera.decimalLatitude),
									intent.getDoubleExtra("poiLon", Globals.virtualCamera.decimalLongitude));
							GeoNode tmpPoi = new GeoNode(newNode.jsonNodeInfo);
							tmpPoi.setClimbingType(OsmEntity.EntityClimbingType.route);

							return tmpPoi;
						}

						OsmNode osmNode = AppDatabase.getInstance(EditNodeActivity.this).osmNodeDao()
								.find(OsmEntity.EntityOsmType.node, poiId);
						if (osmNode == null) {
							return null;
						}
						mapEditZoom = Math.max(MAP_EDIT_ZOOM_LEVEL, ClimbingGeometryBuilder.zoomsAt(
								EditNodeActivity.this, new DataManager(), new MapCoordinate(
										osmNode.decimalLatitude, osmNode.decimalLongitude))
								.nodeZoom(poiId));
						try {
							// A copy, so that leaving without saving changes nothing.
							GeoNode node = new GeoNode(new JSONObject(osmNode.jsonNodeInfo.toString()));
							node.countryIso = osmNode.countryIso;
							return node;
						} catch (JSONException e) {
							return null;
						}
					}

					@Override
					protected void thenDoUiRelatedWork(GeoNode result) {
						if (result == null) {
							DialogBuilder.toastOnMainThread(EditNodeActivity.this, getString(R.string.node_not_found));
							finish();
							return;
						}
						startEditing(result, Collections.emptyList());
						centerOnNode();
						if (editNodeID == 0) {
							dropdownType.setPrompt(getString(R.string.set_new_node_type));
							dropdownType.performClick();
						}
					}
				}));
	}

	/**
	 * Fills the form with the node.
	 *
	 * @param joinedCrags crags the node is in that are not stored so yet, see ParentMembership
	 */
	private void startEditing(GeoNode node, List<OsmCollectionEntity> joinedCrags) {
		editNode = node;
		originalJson = OsmElements.copy(node.jsonNodeInfo);
		nameRequired = editNodeID == 0 || !node.getName().trim().isEmpty();
		ViewGroup containerCrags = findViewById(R.id.containerCrags);
		containerCrags.removeAllViews();
		cragMembership = new ParentMembership(this, screenLoads, containerCrags,
				ParentMembership.Kind.CRAG, editNode.osmID, () -> editNode,
				() -> mapWidget.getVisibleBounds(), joinedCrags);
		cragMembership.setParentEditor(crag -> openCragEditor(crag));
		buildUi();
		updateMapMarker();
		// Not again when the advanced editor hands the node back: its changes are the user's.
		JSONObject loaded = currentEdits();
		loadedEdits = loaded == null ? null : EditSnapshot.of(loaded);
	}

	private void centerOnNode() {
		mapWidget.centerOnLocation(new MapCoordinate(
				editNode.decimalLatitude, editNode.decimalLongitude, editNode.elevationMeters),
				mapEditZoom);
	}

	private void buildPopupMenu() {
		FloatingActionButton fab = findViewById(R.id.fab);
		fab.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View view) {
				// Nor while busy: the advanced editor's node would come back to a form that has
				// closed or moved on to the next node, and another editor would get a node whose
				// save is still being written.
				if (editNode == null || busy()) {
					return;
				}
				//Creating the instance of PopupMenu
				PopupMenu popup = new PopupMenu(EditNodeActivity.this, view);
				popup.getMenuInflater().inflate(R.menu.edit_options, popup.getMenu());

				popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
					public boolean onMenuItemClick(MenuItem item) {
						// The menu stays open while a save is written and while "Save and add
						// another" loads the next node.
						if (editNode == null || busy()) {
							return true;
						}
						String urlFormat;
						Intent intent;

						int id = item.getItemId();
						if (id == R.id.advanceEditor) {
							JSONObject edited = resolveEdits();
							if (edited == null) {
								return true;
							}
							intent = new Intent(EditNodeActivity.this, EditNodeAdvancedActivity.class);
							intent.putExtra("nodeJson", edited.toString());
							startActivityForResult(intent, REQUEST_ADVANCED_EDITOR);
						} else if (id == R.id.openStreetMapEditor) {
							if (editNodeID > 0) {
								urlFormat = String.format(Locale.ROOT, "https://www.openstreetmap.org/edit?node=%d",
										editNodeID);
							} else {
								urlFormat = String.format(Locale.ROOT, "https://www.openstreetmap.org/edit#map=21/%f/%f",
										editNode.decimalLatitude, editNode.decimalLongitude);
							}

							ExternalEditor.open(EditNodeActivity.this, urlFormat, isEdited());
						} else if (id == R.id.vespucci) {
							MapBounds bbox = DataManager.computeBoundingBox(new Vector4d(editNode.decimalLatitude, editNode.decimalLongitude, editNode.elevationMeters, 0), 10);
							urlFormat = String.format(Locale.ROOT, "josm:/load_and_zoom?left=%f&bottom=%f&right=%f&top=%f",
									bbox.getWest(), bbox.getSouth(), bbox.getEast(), bbox.getNorth());

							if (editNodeID > 0) {
								// In the form JOSM's remote control documents, which Vespucci
								// follows: "node" and the id the node was loaded by.
								urlFormat = urlFormat + "&select=node" + editNodeID;
							}

							ExternalEditor.open(EditNodeActivity.this, urlFormat, isEdited());
						}
						return true;
					}
				});
				popup.show();
			}
		});
	}

	private void buildNodeFragments() {
		nameTags = new NameTags(editNode, this, containerName);
		locationTags = new LocationTags(editNode, this, containerTags);
		ITags generalTags = new GeneralTags(editNode, this, containerGeneral);
		routeTags = new RouteTags(editNode, this, containerTags);
		ITags cragTags = new CragTags(editNode, this, containerTags);
		ITags artificialTags = new ArtificialTags(editNode, this, containerTags);
		ITags contactInfoTags = new ContactTags(editNode, this, containerTags);
		ITags otherTags = new OtherTags(editNode, this, containerTags);

		allTagsHandlers.add(nameTags);
		allTagsHandlers.add(locationTags);
		allTagsHandlers.add(generalTags);
		allTagsHandlers.add(routeTags);
		allTagsHandlers.add(cragTags);
		allTagsHandlers.add(artificialTags);
		allTagsHandlers.add(contactInfoTags);
		allTagsHandlers.add(otherTags);

		List<ITags> tags = new ArrayList<>();
		tags.add(nameTags);
		tags.add(locationTags);
		tags.add(generalTags);
		tags.add(routeTags);
		nodeTypesTags.put(OsmEntity.EntityClimbingType.route, tags);

		tags = new ArrayList<>();
		tags.add(nameTags);
		tags.add(locationTags);
		tags.add(generalTags);
		tags.add(cragTags);
		nodeTypesTags.put(OsmEntity.EntityClimbingType.crag, tags);

		tags = new ArrayList<>();
		tags.add(nameTags);
		tags.add(locationTags);
		tags.add(generalTags);
		tags.add(cragTags);
		nodeTypesTags.put(OsmEntity.EntityClimbingType.area, tags);

		tags = new ArrayList<>();
		tags.add(nameTags);
		tags.add(locationTags);
		tags.add(generalTags);
		tags.add(artificialTags);
		tags.add(contactInfoTags);
		nodeTypesTags.put(OsmEntity.EntityClimbingType.artificial, tags);

		tags = new ArrayList<>();
		tags.add(nameTags);
		tags.add(locationTags);
		tags.add(generalTags);
		tags.add(otherTags);
		nodeTypesTags.put(OsmEntity.EntityClimbingType.others, tags);
	}

	private void buildUi() {
		containerName.removeAllViews();
		containerTags.removeAllViews();
		containerGeneral.removeAllViews();
		nodeTypesTags.clear();
		allTagsHandlers.clear();
		buildNodeFragments();

		nodeTypes = OsmEntity.EntityClimbingType.nodeEditorValues(editNode.getNodeType());
		dropdownType.setOnItemSelectedListener(null);
		dropdownType.setAdapter(new SpinnerMarkerArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, nodeTypes, editNode));
		dropdownType.setSelection(Arrays.asList(nodeTypes).indexOf(editNode.getNodeType()));
		showSections();
		cragMembership.setCanAdd(editNode.getNodeType() == OsmEntity.EntityClimbingType.route);

		// With the sections showing and before any change.
		GeoNode untouched = new GeoNode(OsmElements.copy(originalJson));
		synchronizeNode(untouched);
		untouchedJson = untouched.jsonNodeInfo;

		dropdownType.setOnItemSelectedListener(SpinnerUtils.onItemSelected(pos -> {
			// The spinner also reports the selection it starts with.
			if (nodeTypes[pos] != editNode.getNodeType()) {
				switchNodeType(nodeTypes[pos]);
				updateMapMarker();
			}
		}));
	}

	private void switchNodeType(OsmEntity.EntityClimbingType type) {
		for (ITags tags : sectionsOf(editNode)) {
			tags.hideTags();
		}

		editNode.setClimbingType(type);

		showSections();
		cragMembership.setCanAdd(type == OsmEntity.EntityClimbingType.route);
	}

	private void showSections() {
		for (ITags tags : sectionsOf(editNode)) {
			tags.showTags();
		}
		findViewById(R.id.textRouteTop).setVisibility(editNode.isRouteTop() ? View.VISIBLE : View.GONE);
	}

	/**
	 * The form sections of a node. A route's top only marks where the route ends, so the route's
	 * grade and details are left to its start.
	 */
	private List<ITags> sectionsOf(GeoNode node) {
		List<ITags> sections = nodeTypesTags.get(node.getNodeType());
		if (!node.isRouteTop()) {
			return sections;
		}
		List<ITags> topSections = new ArrayList<>(sections);
		topSections.remove(routeTags);
		return topSections;
	}

	/**
	 * Opens the crag, one the route is in or a new one, as part of this edit, with the route as the
	 * form has it and the areas changed so far; the crag comes back with the areas it joined or
	 * left, to be saved with the route.
	 */
	private void openCragEditor(OsmCollectionEntity crag) {
		if (busy()) {
			return;
		}
		JSONObject edited = resolveEdits();
		if (edited == null) {
			return;
		}
		Intent intent = new Intent(this, EditRelationActivity.class);
		intent.putExtra(EditRelationActivity.EXTRA_RELATION_JSON, crag.jsonNodeInfo.toString());
		intent.putExtra(EditRelationActivity.EXTRA_MEMBER_JSON, edited.toString());
		EditRelationActivity.putParents(intent, cragMembership.changedGrandparents());
		cragEditorOpen = true;
		startActivityForResult(intent, REQUEST_CRAG_EDITOR);
	}

	/**
	 * Whether the form is saving or deleting, or a crag's editor is being opened or is open, so
	 * that it starts no other write and opens no other crag's editor. Two taps that come together,
	 * such as Save and a crag, would otherwise close the form under the crag's editor, whose crag
	 * then comes back to nobody; the second tap is ignored, and the user can tap again.
	 */
	private boolean busy() {
		return writing || cragEditorOpen
				|| (cragMembership != null && cragMembership.isCreatingParent());
	}

	@Override
	public void doRefresh() {
		updateMapMarker();
	}

	/** The node with the user's changes, or null when a field can't be read. */
	private JSONObject resolveEdits() {
		if (!synchronizeNode(editNode)) {
			return null;
		}
		return FormChanges.resolve(originalJson, untouchedJson, editNode.jsonNodeInfo);
	}

	/**
	 * What resolveEdits would give now, read into a copy of the node, so that the node stays as it
	 * is and a field that can't be read shows nothing: null then.
	 */
	private JSONObject currentEdits() {
		if (!locationTags.canSave()) {
			return null;
		}
		GeoNode current = new GeoNode(OsmElements.copy(editNode.jsonNodeInfo));
		// The type the form shows, whose sections are written.
		current.setClimbingType(editNode.getNodeType());
		if (!writeForm(current)) {
			return null;
		}
		return FormChanges.resolve(originalJson, untouchedJson, current.jsonNodeInfo);
	}

	/**
	 * Whether the user changed anything since the node was loaded, so that leaving without saving
	 * would lose it: in the form, its type, its position on the map or in the A.R., in the advanced
	 * editor, or its crags. A form that can't be read counts as changed. Shows nothing and leaves
	 * the node as it is.
	 */
	private boolean isEdited() {
		if (editNode == null) {
			// Still loading, or loading the next node after a save: nothing to lose.
			return false;
		}
		return EditSnapshot.changed(loadedEdits, currentEdits()) || cragMembership.isEdited();
	}

	/**
	 * Cancel and back: closes the editor, after asking when that loses changes. Not while a save
	 * or a delete is written: what the form has is being stored, so nothing is lost, and the
	 * editor closes at once, as the write goes on without it.
	 */
	private void leave() {
		DiscardQuestion.ask(this, !writing && isEdited(), this::finish);
	}

	public void onClick(View v) {
		int id = v.getId();
		if (id == R.id.ButtonCancel) {
			leave();
		} else if (editNode == null) {
			// Still loading.
			return;
		} else if (busy()) {
			return;
		} else if (id == R.id.ButtonSave) {
			save(this::finish);
		} else if (id == R.id.ButtonSaveAndAdd) {
			save(this::addAnother);
		} else if (id == R.id.ButtonDelete) {
			if (refusedForDownload(false)) {
				return;
			}
			String message = getString(R.string.delete_confirmation_message);
			List<String> crags = cragMembership.storedParentNames();
			if (!crags.isEmpty()) {
				message += "\n\n" + getString(R.string.delete_also_from_crags, TextUtils.join(", ", crags));
			}
			new AlertDialog.Builder(this)
					.setTitle(getResources().getString(R.string.delete_confirmation, editNode.getName()))
					.setMessage(message)
					.setIcon(android.R.drawable.ic_dialog_alert)
					.setPositiveButton(android.R.string.yes, new DialogInterface.OnClickListener() {

						public void onClick(DialogInterface dialog, int whichButton) {
							// A download may have started while the question was open.
							if (refusedForDownload(false)) {
								return;
							}
							writing = true;
							Constants.DB_EXECUTOR
									.execute(new WriteTask<Boolean>() {
										@Override
										protected Boolean doWork() {
											return new OsmEditStore(EditNodeActivity.this)
													.deleteNode(editNode.osmID);
										}

										@Override
										protected void thenOnOpenScreen(Boolean deleted) {
											if (deleted) {
												finish();
											} else {
												writing = false;
												DialogBuilder.showErrorDialog(EditNodeActivity.this,
														getString(R.string.node_part_of_way), null);
											}
										}
									});
						}
					})
					.setNegativeButton(android.R.string.no, null).show();
		}
	}

	/**
	 * Saves the node with its crags, then runs then on the UI thread, unless the user has left the
	 * screen by then, see WriteTask. If the node or one of its crags or areas is no longer stored,
	 * nothing is saved: the user is told, and the form stays open as it is, to be left with
	 * Cancel.
	 */
	private void save(Runnable then) {
		if (refusedForDownload(true)) {
			return;
		}
		JSONObject edited = resolveEdits();
		if (edited == null) {
			return;
		}
		if (nameRequired && !nameTags.checkNameGiven()) {
			return;
		}
		final OsmNode savedNode = new OsmNode(edited);
		// The crags, then their areas.
		final List<OsmCollectionEntity> relations = cragMembership.changedParents();
		writing = true;
		Constants.DB_EXECUTOR
				.execute(new WriteTask<ElementNotStoredException>() {
					@Override
					protected ElementNotStoredException doWork() {
						try {
							new OsmEditStore(EditNodeActivity.this)
									.save(Collections.singletonList(savedNode), relations);
							return null;
						} catch (ElementNotStoredException e) {
							return e;
						}
					}

					@Override
					protected void thenOnOpenScreen(ElementNotStoredException notStored) {
						if (notStored == null) {
							then.run();
							return;
						}
						writing = false;
						DialogBuilder.showErrorDialog(EditNodeActivity.this,
								getString(notStored.osmType == OsmEntity.EntityOsmType.node
										? R.string.element_not_stored : R.string.parent_not_stored),
								null);
					}
				});
	}

	/**
	 * Whether a download keeps the form from being written, as it rewrites the stored elements the
	 * form started from; the user is told, and the form stays as it is. One is running: the user can
	 * try again once it has finished. One was written since the node was loaded, which only matters
	 * for a save, as a delete starts from the stored node: the form has to be opened again.
	 */
	private boolean refusedForDownload(boolean saving) {
		int message;
		if (DownloadService.isActive()) {
			message = R.string.edit_blocked_by_download;
		} else if (saving && DownloadService.importCount() != loadedImportCount) {
			message = R.string.edit_outdated_by_download;
		} else {
			return false;
		}
		DialogBuilder.showErrorDialog(this, getString(message), null);
		return true;
	}

	/**
	 * Starts the form over on a new node where the saved one is, of its type, in no crag: the user
	 * picks its crags, as for any new node. The map and the A.R. stay as they are, the A.R. still
	 * tied to the map, so that it need not be aligned again.
	 */
	private void addAnother() {
		final double latitude = editNode.decimalLatitude;
		final double longitude = editNode.decimalLongitude;
		final OsmEntity.EntityClimbingType type = editNode.getNodeType();
		// Loading again until the new node is in.
		editNode = null;
		editNodeID = 0;
		// The next node's crags are read from now on.
		loadedImportCount = DownloadService.importCount();
		hideKeyboard();
		// The saved node now shows among the others.
		mapWidget.invalidateData();
		arPlacement.nextNode();
		Constants.DB_EXECUTOR
				.execute(screenLoads.add(new UiRelatedTask<GeoNode>() {
					@Override
					protected GeoNode doWork() {
						OsmEditStore store = new OsmEditStore(EditNodeActivity.this);
						GeoNode node = new GeoNode(store.newNode(latitude, longitude).jsonNodeInfo);
						node.setClimbingType(type);
						return node;
					}

					@Override
					protected void thenDoUiRelatedWork(GeoNode node) {
						startEditing(node, Collections.emptyList());
						// The save is done, and the form has the next node.
						writing = false;
						// Back to the map, to place it.
						((ScrollView) findViewById(R.id.geoNodeEditView)).smoothScrollTo(0, 0);
					}
				}));
	}

	private void hideKeyboard() {
		View focused = getCurrentFocus();
		if (focused == null) {
			return;
		}
		focused.clearFocus();
		((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
				.hideSoftInputFromWindow(focused.getWindowToken(), 0);
	}

	/**
	 * Moves the node, keeping its elevation.
	 */
	private void moveNode(double latitude, double longitude) {
		if (editNode == null) {
			return;
		}
		editNode.updatePOILocation(latitude, longitude, editNode.elevationMeters);
		updateMapMarker();
		locationTags.updateLocation();
	}

	public void updateMapMarker() {
		if (editNode != null) {
			DisplayableGeoNode marker = new DisplayableGeoNode(editNode, false);
			mapWidget.setEditMarker(marker);
			arPlacement.setNode(marker);
		}
	}

	private boolean synchronizeNode(GeoNode node) {
		boolean success = writeForm(node);
		updateMapMarker();
		return success;
	}

	/** Writes the sections of the node's type into it, and takes the other sections' tags out. */
	private boolean writeForm(GeoNode node) {
		boolean success = true;
		List<ITags> activeTags = sectionsOf(node);
		for (ITags tag : allTagsHandlers) {
			if (!activeTags.contains(tag)) {
				tag.cancelNode(node);
			}
		}

		for (ITags tags : activeTags) {
			success &= tags.saveToNode(node);
		}
		return success;
	}

	@Override
	public void updateOrientation(OrientationManager.OrientationEvent event) {
		super.updateOrientation(event);
		arPlacement.onOrientation(event);
	}

	@Override
	public void updatePosition(double pDecLatitude, double pDecLongitude, double pMetersAltitude, double accuracy) {
		super.updatePosition(pDecLatitude, pDecLongitude, pMetersAltitude, accuracy);
		arPlacement.onLocation(pDecLatitude, pDecLongitude, barometer.anchor(pMetersAltitude),
				accuracy);
	}

	@Override
	protected void onStart() {
		super.onStart();
		arPlacement.onStart();
	}

	@Override
	protected void onResume() {
		super.onResume();
		arPlacement.onResume();

		deviceLocationManager.requestUpdates(this);
		orientationManager.requestUpdates(this);
		barometer.start();
	}

	@Override
	protected void onPause() {
		deviceLocationManager.stopUpdates();
		orientationManager.stopUpdates();
		barometer.stop();
		arPlacement.onPause();
		super.onPause();
	}

	@Override
	protected void onStop() {
		arPlacement.onStop();
		super.onStop();
	}

	@Override
	public void onLowMemory() {
		super.onLowMemory();
		arPlacement.onLowMemory();
	}

	@Override
	protected void onDestroy() {
		// Null when onCreate turned the editor away during a download.
		if (arPlacement != null) {
			arPlacement.onDestroy();
		}
		super.onDestroy();
	}

	@Override
	protected void onSaveInstanceState(Bundle outState) {
		arPlacement.onSaveInstanceState(outState);
		super.onSaveInstanceState(outState);
	}

	protected void onActivityResult(int requestCode, int resultCode,
	                                Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		if (requestCode == REQUEST_CRAG_EDITOR) {
			// Back, saved or not.
			cragEditorOpen = false;
			if (resultCode != RESULT_OK) {
				return;
			}
			try {
				cragMembership.parentEdited(new OsmCollectionEntity(new JSONObject(
								data.getStringExtra(EditRelationActivity.EXTRA_RELATION_JSON))),
						EditRelationActivity.parents(data));
			} catch (JSONException e) {
				e.printStackTrace();
			}
			return;
		}
		if (requestCode == REQUEST_ADVANCED_EDITOR && resultCode == RESULT_OK) {
			try {
				// The advanced editor's result is taken as it is, and the form starts from it.
				originalJson = new JSONObject(data.getStringExtra("nodeJson"));
			} catch (JSONException e) {
				e.printStackTrace();
				return;
			}
			editNode = new GeoNode(OsmElements.copy(originalJson));
			centerOnNode();
			buildUi();
			updateMapMarker();
		}
	}
}

package com.climbtheworld.app.utils.views.dialogs;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.climbtheworld.app.R;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.marker.MarkerUtils;
import com.climbtheworld.app.map.marker.NodeDisplayFilters;
import com.climbtheworld.app.map.marker.PoiMarkerDrawable;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.widget.climbing.ClimbingParent;
import com.climbtheworld.app.map.widget.climbing.ClimbingRouteCounter;
import com.climbtheworld.app.map.widget.climbing.ClusterContentResolver;
import com.climbtheworld.app.map.widget.climbing.RouteRelation;
import com.climbtheworld.app.map.widget.climbing.RouteWay;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.utils.constants.Constants;
import com.climbtheworld.app.utils.views.ClimbingPoiRow;
import com.climbtheworld.app.utils.views.FilteredListAdapter;
import com.climbtheworld.app.utils.views.TextWatchers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import needle.UiRelatedTask;

/**
 * Lists what a map cluster holds, see ClimbingPoiRow: the outermost relations its POIs belong to,
 * followed by the POIs that are in no relation. Each entry opens its own info dialog, but those
 * the display filters leave out, which fade out and open nothing, as on the map.
 */
public class ClusterDialogBuilder {
	// Larger than any relation rank, so single POIs sort after every relation.
	private static final int POI_RANK_OFFSET = 10;

	private ClusterDialogBuilder() {
		//hide constructor
	}

	/**
	 * @param onZoomIn zooms the map into the cluster, offered as a dialog button
	 */
	public static void showClusterDialog(AppCompatActivity parent, List<DisplayableGeoNode> pois,
	                                     Runnable onZoomIn) {
		DialogBuilder.showLoadingDialogue(parent,
				parent.getResources().getString(R.string.loading_message), null);
		Constants.ASYNC_TASK_EXECUTOR.execute(new UiRelatedTask<List<ClusterEntry>>() {
			@Override
			protected List<ClusterEntry> doWork() {
				return loadEntries(parent, pois);
			}

			@Override
			protected void thenDoUiRelatedWork(List<ClusterEntry> entries) {
				DialogBuilder.dismissLoadingDialogue();
				// As on the map, with the filter badge while the cluster holds only what matches
				// the display filters.
				showDialog(parent, parent.getResources().getString(
								R.string.points_of_interest_value, pois.size()),
						MarkerUtils.getClusterIcon(parent,
								DisplayableGeoNode.CLUSTER_DEFAULT_COLOR,
								DisplayableGeoNode.POI_ICON_ALPHA_VISIBLE,
								NodeDisplayFilters.hasFilters(Configs.instance(parent))),
						entries, onZoomIn);
			}
		});
	}

	/**
	 * Lists the routes ending at a top, see RouteWay.Top, for the user to open one of them: the
	 * top says nothing of any one of them. Likewise the pitches starting from the anchor
	 * between two pitches of a route relation, and the routes starting at a node with no pin of
	 * its own, see RouteWay.Start, where the list leaves no pin to tap, as that of a cluster.
	 *
	 * @param top    the top, or the start, whose pin heads the list
	 * @param routes its routes, and the pitches starting from it
	 */
	public static void showRouteTopDialog(AppCompatActivity parent, GeoNode top,
	                                      List<GeoNode> routes) {
		DialogBuilder.showLoadingDialogue(parent,
				parent.getResources().getString(R.string.loading_message), null);
		Constants.ASYNC_TASK_EXECUTOR.execute(new UiRelatedTask<List<ClusterEntry>>() {
			@Override
			protected List<ClusterEntry> doWork() {
				return loadRouteEntries(parent, routes);
			}

			@Override
			protected void thenDoUiRelatedWork(List<ClusterEntry> entries) {
				DialogBuilder.dismissLoadingDialogue();
				showDialog(parent, parent.getResources().getQuantityString(
								routeTopTitle(top, routes), routes.size(), routes.size()),
						routeTopIcon(parent, top), entries, null);
			}
		});
	}

	// The pin heading the list, as on the map: of a start, that of its first route, the easiest,
	// whose pin the start itself is.
	private static Drawable routeTopIcon(AppCompatActivity parent, GeoNode top) {
		return new PoiMarkerDrawable(parent, new DisplayableGeoNode(top),
				PoiMarkerDrawable.PinShape.slim).getDrawable();
	}

	// What the list of an anchor is of: the routes ending there, the pitches starting from it,
	// or both; or of a start, the routes starting there.
	private static int routeTopTitle(GeoNode top, List<GeoNode> routes) {
		if (top instanceof RouteWay.Start) {
			return R.plurals.route_start_routes;
		}
		int pitches = 0;
		for (GeoNode route : routes) {
			if (route instanceof RouteRelation.Pitch) {
				pitches++;
			}
		}
		if (pitches == 0) {
			return R.plurals.route_top_routes;
		}
		return pitches == routes.size() ? R.plurals.anchor_pitches : R.plurals.anchor_routes;
	}

	/**
	 * A list to pick from, over the map: as tall as its entries, up to the screen, and closed
	 * by a tap outside it, unlike the full screen dialog of the entry picked.
	 *
	 * @param onZoomIn null for a list with nothing to zoom into
	 */
	private static void showDialog(AppCompatActivity parent, String title, Drawable icon,
	                               List<ClusterEntry> entries, Runnable onZoomIn) {
		AlertDialog alertDialog = DialogBuilder.getNewDialog(parent);
		alertDialog.setCancelable(true);
		alertDialog.setCanceledOnTouchOutside(true);
		alertDialog.setView(buildClusterDialog(parent, alertDialog.getListView(), title, icon,
				entries));
		DialogueUtils.addOkButton(parent, alertDialog);
		if (onZoomIn != null) {
			alertDialog.setButton(DialogInterface.BUTTON_NEUTRAL,
					parent.getResources().getString(R.string.zoom_in), (dialog, which) -> {
						dialog.dismiss();
						onZoomIn.run();
					});
		}
		alertDialog.create();
		// The filter field takes the focus, but the list is what the user came for.
		alertDialog.getWindow().setSoftInputMode(
				WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
		alertDialog.show();
	}

	private static View buildClusterDialog(AppCompatActivity parent, ViewGroup container,
	                                       String title, Drawable icon,
	                                       List<ClusterEntry> entries) {
		View result = parent.getLayoutInflater()
				.inflate(R.layout.fragment_dialog_cluster, container, false);

		((TextView) result.findViewById(R.id.textTitle)).setText(title);
		((ImageView) result.findViewById(R.id.imageIcon)).setImageDrawable(icon);
		// Neither a cluster nor the top of several routes is an OSM element to share, edit or
		// navigate to.
		result.findViewById(R.id.menu).setVisibility(View.GONE);

		// The dialog closes with the other dialogs.
		ClimbingPoiRow rows = new ClimbingPoiRow(parent, null);
		FilteredListAdapter<ClusterEntry> adapter = new FilteredListAdapter<ClusterEntry>(entries) {
			@Override
			protected boolean isVisible(int i, String filter) {
				return initialList.get(i).getName().toLowerCase().contains(filter);
			}

			@Override
			public View getView(int i, View view, ViewGroup viewGroup) {
				ClusterEntry entry = visibleList.get(i);
				DisplayableGeoNode pin = new DisplayableGeoNode(entry.poi);
				pin.setGhost(entry.filteredOut);
				view = rows.build(view, pin, entry.getName(), entry.parentLabel);
				if (entry.filteredOut) {
					view.setOnClickListener(null);
					view.setClickable(false);
				} else {
					view.setOnClickListener(clicked -> entry.showInfo(parent));
				}
				return view;
			}
		};

		EditText filter = result.findViewById(R.id.editFind);
		filter.addTextChangedListener(TextWatchers.afterTextChanged(s -> adapter.applyFilter(s.toString())));

		((ListView) result.findViewById(R.id.listGroupItems)).setAdapter(adapter);
		return result;
	}

	private static List<ClusterEntry> loadEntries(AppCompatActivity parent,
	                                              List<DisplayableGeoNode> pois) {
		ClusterContentResolver.Content content =
				ClusterContentResolver.forDatabase(parent).resolve(pois);
		ClimbingRouteCounter routeCounter = ClimbingRouteCounter.forDatabase(parent);
		List<ClusterEntry> result = new ArrayList<>();
		for (OsmCollectionEntity relation : content.relations) {
			MapCoordinate center = DataManager.collectionCenter(relation);
			GeoNode poi = routeCounter.pin(relation, center);
			result.add(new ClusterEntry(poi, relation, center,
					ClimbingParent.labelOf(parent, poi), routeCounter.isFilteredOut(poi)));
		}
		for (DisplayableGeoNode poi : content.pois) {
			result.add(new ClusterEntry(poi.geoNode, null, null,
					ClimbingParent.labelOf(parent, poi.geoNode),
					routeCounter.isFilteredOut(poi.geoNode)));
		}
		// From the outermost relations down to the single POIs.
		Collections.sort(result, Comparator.comparingInt(ClusterEntry::getRank)
				.thenComparing(ClusterEntry::getName, String.CASE_INSENSITIVE_ORDER));
		return result;
	}

	// The routes themselves, by name, and not the crags and areas they are in, as a cluster's.
	private static List<ClusterEntry> loadRouteEntries(AppCompatActivity parent,
	                                                   List<GeoNode> routes) {
		ClimbingRouteCounter routeCounter = ClimbingRouteCounter.forDatabase(parent);
		List<ClusterEntry> result = new ArrayList<>();
		for (GeoNode route : routes) {
			result.add(new ClusterEntry(route, null, null, ClimbingParent.labelOf(parent, route),
					routeCounter.isFilteredOut(route)));
		}
		Collections.sort(result, Comparator.comparing(ClusterEntry::getName,
				String.CASE_INSENSITIVE_ORDER));
		return result;
	}

	/**
	 * A relation (with its center) or a single POI (without), with what it is part of.
	 *
	 * @param filteredOut whether the display filters leave it out, see
	 *                    ClimbingRouteCounter.isFilteredOut
	 */
	private record ClusterEntry(GeoNode poi, OsmCollectionEntity relation,
	                            MapCoordinate coordinate, String parentLabel,
	                            boolean filteredOut) {

		private String getName() {
			return !poi.getName().isEmpty() ? poi.getName() : Long.toString(poi.osmID);
		}

		/**
		 * Relations before POIs, each from the widest kind of place to a single route.
		 */
		private int getRank() {
			int typeRank;
			switch (poi.getNodeType()) {
				case area:
					typeRank = 0;
					break;
				case crag:
					typeRank = 1;
					break;
				case artificial:
					typeRank = 2;
					break;
				case route:
					typeRank = 3;
					break;
				default:
					typeRank = 4;
					break;
			}
			return relation != null ? typeRank : POI_RANK_OFFSET + typeRank;
		}

		private void showInfo(AppCompatActivity parent) {
			if (relation == null) {
				NodeDialogBuilder.showNodeInfoDialog(parent, poi);
			} else {
				NodeDialogBuilder.showCollectionInfoDialog(parent, relation, coordinate);
			}
		}
	}
}

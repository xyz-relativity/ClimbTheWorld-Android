package com.climbtheworld.app.utils.views.dialogs;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.climbtheworld.app.R;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.converter.tools.GradeSystem;
import com.climbtheworld.app.map.DisplayableGeoNode;
import com.climbtheworld.app.map.marker.MarkerUtils;
import com.climbtheworld.app.map.marker.PoiMarkerDrawable;
import com.climbtheworld.app.map.marker.StyleGrid;
import com.climbtheworld.app.map.model.MapCoordinate;
import com.climbtheworld.app.map.widget.climbing.ClimbingParent;
import com.climbtheworld.app.map.widget.climbing.ClimbingRouteCounter;
import com.climbtheworld.app.map.widget.climbing.RouteStandIn;
import com.climbtheworld.app.storage.CachedDataManager;
import com.climbtheworld.app.storage.DataManager;
import com.climbtheworld.app.storage.database.ClimbingTags;
import com.climbtheworld.app.storage.database.GeoNode;
import com.climbtheworld.app.storage.database.OsmCollectionEntity;
import com.climbtheworld.app.storage.database.OsmEntity;
import com.climbtheworld.app.storage.database.OsmNode;
import com.climbtheworld.app.storage.edit.RelationMembers;
import com.climbtheworld.app.storage.logbook.LogBookFilter;
import com.climbtheworld.app.utils.Globals;
import com.climbtheworld.app.utils.constants.Constants;
import com.climbtheworld.app.utils.views.CollapsibleCards;
import com.climbtheworld.app.utils.views.GradeHistogram;
import com.climbtheworld.app.utils.views.GradeHistogramView;
import com.climbtheworld.app.utils.views.GradeViewUtils;
import com.climbtheworld.app.utils.views.ListViewItemBuilder;
import com.climbtheworld.app.utils.views.MemberIconCard;
import com.climbtheworld.app.utils.views.TextWatchers;

import org.json.JSONException;
import org.json.JSONObject;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;

import needle.UiRelatedTask;

public class NodeDialogBuilder {
	private static final int INFO_DIALOG_STYLE_ICON_SIZE = Globals.convertDpToPixel(10).intValue();
	private static final int MEMBER_CARD_STYLE_ICON_SIZE = Globals.convertDpToPixel(16).intValue();
	/** The icons of a crag card's style strip, as big as list_item_climbing_member_style_slot's. */
	private static final int STYLE_STRIP_ICON_SIZE = Globals.convertDpToPixel(20).intValue();

	private NodeDialogBuilder() {
		//hide constructor
	}

	private static View buildCollectionDialog(AppCompatActivity activity, ViewGroup container,
	                                          CollectionMember self,
	                                          List<CollectionMember> members) {
		GeoNode relation = self.poi;
		View result = activity.getLayoutInflater()
				.inflate(R.layout.fragment_dialog_collection, container, false);
		LinearLayout elements = result.findViewById(R.id.relationElementsContainer);
		GradeSystem gradeSystem = GradeSystem.fromString(
				Configs.instance(activity).getString(Configs.ConfigKey.usedGradeSystem));
		List<View> memberViews = new ArrayList<>();
		// Whether each member counts in the heading's count, see setMemberCount.
		List<Boolean> counted = new ArrayList<>();
		// Runs once the quick filter has shown or hidden members.
		Runnable afterFilter = () -> {
		};
		if (relation.getNodeType() == OsmEntity.EntityClimbingType.area) {
			int padding = Globals.convertDpToPixel(4).intValue();
			elements.setGravity(Gravity.TOP);
			elements.setPadding(padding, padding, padding, padding);
			// The cards share one scale, so their grade bars compare the members, and so do their
			// histograms.
			int cardGradeScale = 0;
			List<Map<Integer, Integer>> histogramGradeCounts = new ArrayList<>();
			for (CollectionMember member : members) {
				cardGradeScale = Math.max(cardGradeScale, largestGradeRowCount(gradeSystem,
						member.getStyleCounts().keySet(), member.routes));
				for (GeoNode.ClimbingStyle style : GeoNode.ClimbingStyle.values()) {
					histogramGradeCounts.add(member.routes.getGradeCounts(style));
				}
				histogramGradeCounts.add(member.routes.getUnstyledGradeCounts());
			}
			int histogramScale =
					GradeHistogram.largestCount(histogramGradeCounts, GradeSystem.maxGrades);
			// Collapsed to their name and style strip at first, so that many crags fit and the
			// area's own details stay near.
			CollapsibleCards cards = new CollapsibleCards(activity,
					result.findViewById(R.id.buttonToggleElements));
			for (CollectionMember member : members) {
				memberViews.add(buildMemberCard(activity, elements, member, gradeSystem,
						cardGradeScale, histogramScale, cards));
				counted.add(true);
			}
			afterFilter = cards::update;
		} else {
			// Routes are numbered by their order among the relation's route members, the way the
			// map numbers them: a route top goes with its route's bottom.
			int routeNumber = 0;
			for (CollectionMember member : members) {
				boolean isRoute = member.poi.getNodeType() == OsmEntity.EntityClimbingType.route
						&& !member.poi.isRouteTop();
				memberViews.add(
						buildMemberIcon(activity, elements, member, isRoute ? ++routeNumber : 0));
				// A crag counts its routes, as it numbers them: not their tops, nor the rest.
				counted.add(isRoute
						|| relation.getNodeType() != OsmEntity.EntityClimbingType.crag);
			}
		}
		EditText quickFilter = result.findViewById(R.id.editFind);
		for (int index = 0; index < members.size(); index++) {
			CollectionMember member = members.get(index);
			View memberView = memberViews.get(index);
			if (member.filteredOut()) {
				// Faded out, it opens nothing, as a pin the display filters leave out on the map.
				memberView.setClickable(false);
				memberView.setFocusable(false);
			} else {
				memberView.setOnClickListener(
						view -> member.showInfo(activity, quickFilter.getText().toString()));
			}
			elements.addView(memberView);
		}
		Runnable updateCards = afterFilter;
		Runnable updateCount = setMemberCount(result, memberViews, counted);
		setMemberFilter(result, members, memberViews, () -> {
			updateCards.run();
			updateCount.run();
		});
		OsmEntity.EntityClimbingType nodeType = relation.getNodeType();
		if (nodeType == OsmEntity.EntityClimbingType.area) {
			((TextView) result.findViewById(R.id.textElementsTitle)).setText(R.string.crags);
		} else if (nodeType == OsmEntity.EntityClimbingType.crag) {
			((TextView) result.findViewById(R.id.textElementsTitle)).setText(R.string.routes);
		}
		if (nodeType == OsmEntity.EntityClimbingType.area || nodeType == OsmEntity.EntityClimbingType.crag) {
			setCragDetails(activity, result, ClimbingInfo.fromRoutes(self.routes),
					relation.getKey(ClimbingTags.KEY_DESCRIPTION));
			Map<GeoNode.ClimbingStyle, Integer> styleCounts = self.routes.getStyleCounts();
			addStyleRows(activity, result.findViewById(R.id.containerClimbingStylesView),
					gradeSystem, styleCounts, self.routes,
					largestGradeRowCount(gradeSystem, styleCounts.keySet(), self.routes));
		} else {
			result.findViewById(R.id.climbingInfoContainer).setVisibility(View.GONE);
		}
		DialogueUtils.setLocation(activity, result, relation);
		return result;
	}

	/**
	 * Shows right after the heading, in its bold, how many members the list shows, "(12)" as on
	 * the pins: the crags of an area, the routes of a crag. It follows the quick filter. The
	 * members the display filters leave out count, as they are listed, faded out. Hidden when the
	 * list has none to count.
	 *
	 * @param memberViews the view of each member
	 * @param counted     whether each member counts, in the same order
	 * @return counts again, to run once the quick filter has shown or hidden members
	 */
	private static Runnable setMemberCount(View result, List<View> memberViews,
	                                       List<Boolean> counted) {
		TextView countView = result.findViewById(R.id.textElementsCount);
		if (!counted.contains(true)) {
			countView.setVisibility(View.GONE);
			return () -> {
			};
		}
		Runnable update = () -> {
			int shown = 0;
			for (int index = 0; index < memberViews.size(); index++) {
				if (counted.get(index) && memberViews.get(index).getVisibility() == View.VISIBLE) {
					shown++;
				}
			}
			countView.setText(countView.getContext().getString(R.string.count_in_brackets,
					String.valueOf(shown)));
		};
		update.run();
		countView.setVisibility(View.VISIBLE);
		return update;
	}

	/**
	 * Shows only the members with the filter text in their name or in the name of a route they
	 * contain, ignoring case and accents: the crags of an area that have a route of that name,
	 * the routes of a crag. Routes keep their order number while filtered.
	 *
	 * @param memberViews the view of each member, in the same order
	 * @param afterFilter runs once the members are shown or hidden
	 */
	private static void setMemberFilter(View result, List<CollectionMember> members,
	                                    List<View> memberViews, Runnable afterFilter) {
		// Nothing to narrow down to.
		if (members.size() < 2) {
			result.findViewById(R.id.filterContainer).setVisibility(View.GONE);
			return;
		}

		List<List<String>> memberTexts = new ArrayList<>();
		for (CollectionMember member : members) {
			List<String> texts = new ArrayList<>();
			texts.add(LogBookFilter.normalize(member.getName()));
			for (String routeName : member.routes.getRouteNames()) {
				texts.add(LogBookFilter.normalize(routeName));
			}
			memberTexts.add(texts);
		}

		HorizontalScrollView scroll = result.findViewById(R.id.relationElementsScroll);
		View noMatch = result.findViewById(R.id.textNoMatchingElements);
		EditText quickFilter = result.findViewById(R.id.editFind);
		quickFilter.setHint(R.string.quick_filter);
		quickFilter.addTextChangedListener(TextWatchers.afterTextChanged(s -> {
			String filter = LogBookFilter.normalize(s.toString().trim());
			boolean anyVisible = false;
			for (int index = 0; index < memberViews.size(); index++) {
				boolean visible = filter.isEmpty();
				for (String text : memberTexts.get(index)) {
					visible = visible || text.contains(filter);
				}
				memberViews.get(index).setVisibility(visible ? View.VISIBLE : View.GONE);
				anyVisible |= visible;
			}
			noMatch.setVisibility(anyVisible ? View.GONE : View.VISIBLE);
			afterFilter.run();
			// The first match, rather than wherever the full list was scrolled to.
			scroll.scrollTo(0, 0);
		}));
	}

	/**
	 * Member icon with its name underneath, routes prefixed by their order number. One the
	 * display filters leave out fades out, name included, see CollectionMember.filteredOut.
	 */
	private static View buildMemberIcon(AppCompatActivity activity, ViewGroup container,
	                                    CollectionMember member, int routeNumber) {
		View card = activity.getLayoutInflater()
				.inflate(R.layout.list_item_climbing_member_icon, container, false);
		MemberIconCard.show(activity, card, toPin(member), member.getName(), routeNumber);
		return card;
	}

	/** The member's pin, faded out as on the map when the display filters leave it out. */
	private static DisplayableGeoNode toPin(CollectionMember member) {
		DisplayableGeoNode result = new DisplayableGeoNode(member.poi);
		result.setGhost(member.filteredOut());
		return result;
	}

	/**
	 * @param gradeScale     route count of a full length grade bar
	 * @param histogramScale route count of a full height bar of the style strip's histograms
	 * @param cards          collapses the card to its pin, name and style strip, unless it has
	 *                       nothing more
	 */
	private static View buildMemberCard(AppCompatActivity activity, ViewGroup container,
	                                    CollectionMember member, GradeSystem gradeSystem,
	                                    int gradeScale, int histogramScale,
	                                    CollapsibleCards cards) {
		View card = activity.getLayoutInflater()
				.inflate(R.layout.list_item_climbing_member_card, container, false);
		String name = member.getName();

		((ImageView) card.findViewById(R.id.memberCardIcon)).setImageDrawable(
				new PoiMarkerDrawable(activity, toPin(member)).getDrawable());
		TextView nameView = card.findViewById(R.id.memberCardName);
		nameView.setText(name);
		if (member.filteredOut()) {
			// Its rows fade out by themselves, as none of their routes matches.
			nameView.setAlpha(DisplayableGeoNode.GHOST_VIEW_ALPHA);
		}
		String strip = addStyleStrip(activity, card.findViewById(R.id.memberCardStrip), member,
				histogramScale);

		View details = card.findViewById(R.id.memberCardDetails);
		ImageView chevron = card.findViewById(R.id.memberCardChevron);
		if (addStyleRows(activity, card.findViewById(R.id.memberCardStyles), gradeSystem,
				member.getStyleCounts(), member.routes, gradeScale)) {
			cards.add(card, chevron, details);
		} else {
			// Nothing to show under the name.
			details.setVisibility(View.GONE);
			chevron.setVisibility(View.GONE);
		}

		card.setContentDescription(name + strip);
		return card;
	}

	/**
	 * One slot per climbing style, all of them and in the order of the style rows, so that they
	 * line up from card to card, then the unknown style's, for the routes tagged with no style. A
	 * slot is the style's block under the histogram of its routes' grades. The block of a style
	 * with no route, or none matching the display filters, fades out, the unknown style's too.
	 *
	 * @param histogramScale route count of a full height histogram bar
	 * @return what the strip says, for the card's description: each style with routes and their
	 * count
	 */
	private static String addStyleStrip(AppCompatActivity activity, LinearLayout strip,
	                                    CollectionMember member, int histogramScale) {
		ClimbingRouteCounter.RouteSummary routes = member.routes;
		Map<GeoNode.ClimbingStyle, Integer> styleCounts = member.getStyleCounts();
		StringBuilder description = new StringBuilder();
		for (GeoNode.ClimbingStyle style : StyleGrid.all()) {
			Integer styleCount = styleCounts.get(style);
			int count = styleCount != null ? styleCount : 0;
			// Counted from the member's own tags when it has no mapped route: none to filter.
			addStyleSlot(activity, strip, Collections.singletonList(style),
					routes.getGradeCounts(style), routes.getMatchingGradeCounts(style),
					histogramScale,
					(routes.isFiltered() ? routes.getMatchingStyleCount(style) : count) == 0);
			appendCount(activity, description, style.getNameId(), count);
		}
		// All the routes while no filter is on, so none when there are none.
		addStyleSlot(activity, strip, Collections.emptyList(), routes.getUnstyledGradeCounts(),
				routes.getMatchingUnstyledGradeCounts(), histogramScale,
				routes.getMatchingUnstyledRouteCount() == 0);
		appendCount(activity, description, R.string.unknown_style,
				routes.getUnstyledRouteCount());
		return description.toString();
	}

	/**
	 * @param styles  the styles drawn on the slot's block, none for the unknown style
	 * @param fadeOut whether the block fades out, as the pins the display filters leave out
	 */
	private static void addStyleSlot(AppCompatActivity activity, LinearLayout strip,
	                                 List<GeoNode.ClimbingStyle> styles,
	                                 Map<Integer, Integer> gradeCounts,
	                                 Map<Integer, Integer> matchingGradeCounts,
	                                 int histogramScale, boolean fadeOut) {
		View slot = activity.getLayoutInflater()
				.inflate(R.layout.list_item_climbing_member_style_slot, strip, false);
		((GradeHistogramView) slot.findViewById(R.id.memberSlotHistogram))
				.setGrades(gradeCounts, matchingGradeCounts, histogramScale);
		ImageView iconView = slot.findViewById(R.id.memberSlotIcon);
		iconView.setImageDrawable(
				MarkerUtils.getStyleIcon(activity, styles, STYLE_STRIP_ICON_SIZE));
		if (fadeOut) {
			fadeOut(iconView);
		}
		strip.addView(slot);
	}

	/** Adds the name and its count to the description, unless the count is 0. */
	private static void appendCount(AppCompatActivity activity, StringBuilder description,
	                                int nameId, int count) {
		if (count > 0) {
			description.append(", ").append(activity.getString(nameId)).append(' ').append(count);
		}
	}

	/**
	 * One row per climbing style with its route count, each followed by its grade rows, then
	 * one for the routes tagged with no style, so that their grades show too. While a display
	 * filter is on, the counts still cover all the routes, but what holds none matching it fades
	 * out, and the grade bars fade out their share of the routes it leaves out.
	 *
	 * @param gradeScale route count of a full length grade bar
	 * @return false when there are no counted routes and nothing was added.
	 */
	private static boolean addStyleRows(AppCompatActivity activity, LinearLayout container,
	                                    GradeSystem gradeSystem,
	                                    Map<GeoNode.ClimbingStyle, Integer> styleCounts,
	                                    ClimbingRouteCounter.RouteSummary routes,
	                                    int gradeScale) {
		for (GeoNode.ClimbingStyle style : StyleGrid.sorted(styleCounts.keySet())) {
			int count = styleCounts.get(style);
			// Counted from the member's own tags when it has no mapped route: none to filter.
			addStyleRow(activity, container, gradeSystem, Collections.singletonList(style),
					style.getNameId(), count,
					routes.isFiltered() ? routes.getMatchingStyleCount(style) : count,
					routes.getGradeCounts(style), routes.getMatchingGradeCounts(style),
					gradeScale);
		}
		int unstyledCount = routes.getUnstyledRouteCount();
		if (unstyledCount > 0) {
			// No style: the unknown style's block.
			addStyleRow(activity, container, gradeSystem, Collections.emptyList(),
					R.string.unknown_style, unstyledCount, routes.getMatchingUnstyledRouteCount(),
					routes.getUnstyledGradeCounts(), routes.getMatchingUnstyledGradeCounts(),
					gradeScale);
		}
		return !styleCounts.isEmpty() || unstyledCount > 0;
	}

	/**
	 * @param styles              the styles drawn on the row's icon, none for the unknown style
	 * @param matchingCount       how many of the counted routes match the display filters, all
	 *                            of them while none is on; with none, the row fades out
	 * @param matchingGradeCounts the same per grade, see getGradeRows
	 */
	private static void addStyleRow(AppCompatActivity activity, LinearLayout container,
	                                GradeSystem gradeSystem, List<GeoNode.ClimbingStyle> styles,
	                                int nameId, int count, int matchingCount,
	                                SortedMap<Integer, Integer> gradeCounts,
	                                SortedMap<Integer, Integer> matchingGradeCounts,
	                                int gradeScale) {
		View row = activity.getLayoutInflater()
				.inflate(R.layout.list_item_climbing_member_style, container, false);
		ImageView iconView = row.findViewById(R.id.memberStyleIcon);
		iconView.setImageDrawable(
				MarkerUtils.getStyleIcon(activity, styles, MEMBER_CARD_STYLE_ICON_SIZE));
		TextView nameView = row.findViewById(R.id.memberStyleName);
		nameView.setText(nameId);
		TextView countView = row.findViewById(R.id.memberStyleCount);
		countView.setText(String.valueOf(count));
		if (matchingCount == 0) {
			fadeOut(iconView, nameView, countView);
		}
		container.addView(row);
		for (GradeRow gradeRow : getGradeRows(gradeSystem, gradeCounts, matchingGradeCounts)) {
			container.addView(buildGradeRow(activity, container, gradeRow, gradeScale));
		}
	}

	/** Fades the views out, as the pins the display filters leave out. */
	private static void fadeOut(View... views) {
		for (View view : views) {
			view.setAlpha(DisplayableGeoNode.GHOST_VIEW_ALPHA);
		}
	}

	/**
	 * One row per grade, easiest first. Adjacent grade indexes that show the same text in the
	 * grade system are merged into one row.
	 *
	 * @param matchingGradeCounts how many routes of each grade match the display filters, at most
	 *                            gradeCounts'; the same map while no filter is on
	 */
	private static List<GradeRow> getGradeRows(GradeSystem gradeSystem,
	                                           SortedMap<Integer, Integer> gradeCounts,
	                                           SortedMap<Integer, Integer> matchingGradeCounts) {
		List<GradeRow> result = new ArrayList<>();
		String groupName = null;
		int groupGrade = ClimbingRouteCounter.UNKNOWN_GRADE;
		int groupMaxGrade = ClimbingRouteCounter.UNKNOWN_GRADE;
		int groupCount = 0;
		int groupMatchingCount = 0;
		for (Map.Entry<Integer, Integer> entry : gradeCounts.entrySet()) {
			String name = gradeSystem.getGrade(entry.getKey());
			Integer matching = matchingGradeCounts.get(entry.getKey());
			int matchingCount = matching != null ? matching : 0;
			if (name.equals(groupName)) {
				groupMaxGrade = entry.getKey();
				groupCount += entry.getValue();
				groupMatchingCount += matchingCount;
				continue;
			}
			if (groupName != null) {
				result.add(new GradeRow(groupName, groupGrade, groupMaxGrade, groupCount,
						groupMatchingCount));
			}
			groupName = name;
			groupGrade = entry.getKey();
			groupMaxGrade = entry.getKey();
			groupCount = entry.getValue();
			groupMatchingCount = matchingCount;
		}
		if (groupName != null) {
			result.add(new GradeRow(groupName, groupGrade, groupMaxGrade, groupCount,
					groupMatchingCount));
		}
		return result;
	}

	/**
	 * Colour-coded grade with its route count, and a bar in the grade colour as long as the
	 * count is against the scale, growing from the grade towards the count: first the share of
	 * the routes matching the display filters, then that of the rest, faded out. A row with none
	 * matching fades out whole.
	 *
	 * @param scale route count of a full length bar, at least the row's
	 */
	private static View buildGradeRow(AppCompatActivity activity, ViewGroup container,
	                                  GradeRow gradeRow, int scale) {
		View row = activity.getLayoutInflater()
				.inflate(R.layout.list_item_climbing_member_grade, container, false);
		// A merged row is coloured by the easiest of its grades.
		int color = gradeRow.grade() == ClimbingRouteCounter.UNKNOWN_GRADE
				? Color.LTGRAY : Globals.gradeToColorState(gradeRow.grade()).getDefaultColor();
		TextView gradeView = row.findViewById(R.id.memberGradeName);
		gradeView.setText(gradeRow.name());
		GradeViewUtils.styleGradeLabel(gradeView, color);
		GradeConversionDialogBuilder.makeClickable(activity, gradeView, gradeRow.grade(),
				gradeRow.maxGrade());
		TextView countView = row.findViewById(R.id.memberGradeCount);
		countView.setText(String.valueOf(gradeRow.count()));
		if (gradeRow.matchingCount() == 0) {
			fadeOut(gradeView, countView);
		}

		// Each bar's weight is its share of the track.
		View bar = row.findViewById(R.id.memberGradeBar);
		((LinearLayout.LayoutParams) bar.getLayoutParams()).weight =
				(float) gradeRow.matchingCount() / scale;
		bar.setBackgroundTintList(ColorStateList.valueOf(color));
		int filteredOutCount = gradeRow.count() - gradeRow.matchingCount();
		if (filteredOutCount > 0) {
			View filteredOutBar = row.findViewById(R.id.memberGradeBarFilteredOut);
			((LinearLayout.LayoutParams) filteredOutBar.getLayoutParams()).weight =
					(float) filteredOutCount / scale;
			filteredOutBar.setBackgroundTintList(ColorStateList.valueOf(color));
			filteredOutBar.setAlpha(DisplayableGeoNode.GHOST_VIEW_ALPHA);
			filteredOutBar.setVisibility(View.VISIBLE);
		}
		return row;
	}

	/**
	 * @return the largest route count among the grade rows of the styles and of the routes with
	 * no style, for the bars compared with each other to share one scale
	 */
	private static int largestGradeRowCount(GradeSystem gradeSystem,
	                                        Collection<GeoNode.ClimbingStyle> styles,
	                                        ClimbingRouteCounter.RouteSummary routes) {
		List<SortedMap<Integer, Integer>> gradeCounts = new ArrayList<>();
		for (GeoNode.ClimbingStyle style : styles) {
			gradeCounts.add(routes.getGradeCounts(style));
		}
		gradeCounts.add(routes.getUnstyledGradeCounts());
		int result = 0;
		for (SortedMap<Integer, Integer> counts : gradeCounts) {
			for (GradeRow gradeRow : getGradeRows(gradeSystem, counts, counts)) {
				result = Math.max(result, gradeRow.count());
			}
		}
		return result;
	}

	/**
	 * @param dataManager  reads the members, and routeCounter's reads go through it too
	 * @param routeCounter summarizes the routes of each member
	 */
	private static List<CollectionMember> loadCollectionMembers(AppCompatActivity activity,
	                                                            OsmCollectionEntity collection,
	                                                            DataManager dataManager,
	                                                            ClimbingRouteCounter routeCounter)
			throws JSONException {
		List<JSONObject> members = RelationMembers.of(collection.jsonNodeInfo);
		if (members.isEmpty()) {
			return Collections.emptyList();
		}

		List<Long> nodeIds = RelationMembers.nodeRefs(members);
		List<Long> collectionIds = RelationMembers.collectionRefs(members);
		Map<Long, OsmNode> nodes = nodeIds.isEmpty()
				? Collections.emptyMap() : dataManager.loadNodeData(activity, nodeIds);
		Map<String, OsmCollectionEntity> collections = collectionIds.isEmpty()
				? Collections.emptyMap() : dataManager.loadCollectionData(activity, collectionIds);
		List<CollectionMember> result = new ArrayList<>();
		for (JSONObject member : members) {
			long id = RelationMembers.ref(member);
			OsmEntity.EntityOsmType memberType = RelationMembers.osmType(member);
			if (memberType == OsmEntity.EntityOsmType.node) {
				OsmNode node = nodes.get(id);
				if (node != null) {
					GeoNode poi = toGeoNode(node);
					ClimbingRouteCounter.RouteSummary routes = routeCounter.summarize(node);
					result.add(new CollectionMember(poi, null,
							new MapCoordinate(node.decimalLatitude, node.decimalLongitude,
									node.elevationMeters),
							routes, routeCounter.isFilteredOut(poi)));
				}
			} else if (memberType != null) {
				OsmCollectionEntity child = collections.get(
						DataManager.collectionKey(memberType, id));
				if (child != null) {
					MapCoordinate coordinate = DataManager.collectionCenter(child);
					ClimbingRouteCounter.RouteSummary routes = routeCounter.summarize(child);
					GeoNode poi = ClimbingRouteCounter.pin(child, coordinate, routes);
					result.add(new CollectionMember(poi, child, coordinate, routes,
							routeCounter.isFilteredOut(poi)));
				}
			}
		}
		return result;
	}

	private static GeoNode toGeoNode(OsmNode node) throws JSONException {
		JSONObject tags = new JSONObject(node.getTags().toString());
		GeoNode result = new GeoNode(new JSONObject(node.jsonNodeInfo.toString()));
		result.setTags(tags);
		result.countryIso = node.countryIso;
		return result;
	}

	private static void setContactData(AppCompatActivity activity, View result, GeoNode poi) {
		StringBuilder website = new StringBuilder();
		try {
			URL url = new URL(poi.getWebsite());
			website.append("<a href=").append(url).append(">").append(url).append("</a>");
		} catch (MalformedURLException ignored) {
			website.append(poi.getWebsite());
		}
		((TextView) result.findViewById(R.id.editWebsite)).setText(
				Html.fromHtml(website.toString()));
		((TextView) result.findViewById(R.id.editWebsite)).setMovementMethod(
				LinkMovementMethod.getInstance()); //activate links

		((TextView) result.findViewById(R.id.editPhone)).setText(poi.getPhone());
		((TextView) result.findViewById(R.id.editNo)).setText(
				poi.getKey(ClimbingTags.KEY_ADDR_STREETNO));
		((TextView) result.findViewById(R.id.editStreet)).setText(
				poi.getKey(ClimbingTags.KEY_ADDR_STREET));
		((TextView) result.findViewById(R.id.editUnit)).setText(
				poi.getKey(ClimbingTags.KEY_ADDR_UNIT));
		((TextView) result.findViewById(R.id.editCity)).setText(
				poi.getKey(ClimbingTags.KEY_ADDR_CITY));
		((TextView) result.findViewById(R.id.editProvince)).setText(
				poi.getKey(ClimbingTags.KEY_ADDR_PROVINCE));
		((TextView) result.findViewById(R.id.editPostcode)).setText(
				poi.getKey(ClimbingTags.KEY_ADDR_POSTCODE));
	}

	private static void setClimbingStyle(AppCompatActivity parent, View result, GeoNode poi) {
		ViewGroup styles = result.findViewById(R.id.containerClimbingStylesView);

		for (GeoNode.ClimbingStyle styleName : StyleGrid.sorted(poi.getClimbingStyles())) {
			View customView = ListViewItemBuilder.getNonPaddedBuilder(parent)
					.setDescription(parent.getResources().getString(styleName.getNameId()))
					.setIcon(MarkerUtils.getStyleIcon(parent, Collections.singletonList(styleName),
							INFO_DIALOG_STYLE_ICON_SIZE))
					.build();

			styles.addView(customView);
		}
	}

	private static View buildRouteDialog(AppCompatActivity activity, ViewGroup container,
	                                     GeoNode poi) {
		Configs configs = Configs.instance(activity);
		View result = activity.getLayoutInflater()
				.inflate(R.layout.fragment_dialog_route, container, false);

		((TextView) result.findViewById(R.id.editLength)).setText(
				Globals.getDistanceString(poi.getKey(ClimbingTags.KEY_LENGTH)));
		((TextView) result.findViewById(R.id.editPitches)).setText(
				poi.getKey(ClimbingTags.KEY_PITCHES));
		((TextView) result.findViewById(R.id.editBolts)).setText(
				poi.getKey(ClimbingTags.KEY_BOLTS));

		((TextView) result.findViewById(R.id.gradingTitle)).setText(
				activity.getResources().getString(R.string.grade_system,
						activity.getResources().getString(GradeSystem.fromString(
								configs.getString(Configs.ConfigKey.usedGradeSystem)).shortName)));
		((TextView) result.findViewById(R.id.gradeTextView)).setText(
				GradeSystem.fromString(configs.getString(Configs.ConfigKey.usedGradeSystem))
						.getGrade(poi.getLevelId(ClimbingTags.KEY_GRADE_TAG)));

		GradeViewUtils.styleGradeLabel(result.findViewById(R.id.gradeTextView),
				Globals.gradeToColorState(poi.getLevelId(ClimbingTags.KEY_GRADE_TAG))
						.getDefaultColor());
		GradeConversionDialogBuilder.makeClickable(activity,
				result.findViewById(R.id.gradeTextView),
				poi.getLevelId(ClimbingTags.KEY_GRADE_TAG));

		setClimbingStyle(activity, result, poi);

		((TextView) result.findViewById(R.id.editDescription)).setText(
				poi.getKey(ClimbingTags.KEY_DESCRIPTION));

		DialogueUtils.setLocation(activity, result, poi);

		return result;
	}

	private static View buildArtificialDialog(AppCompatActivity activity, ViewGroup container,
	                                          GeoNode poi) {
		View result = activity.getLayoutInflater()
				.inflate(R.layout.fragment_dialog_artificial, container, false);

		((TextView) result.findViewById(R.id.editDescription)).setText(
				poi.getKey(ClimbingTags.KEY_DESCRIPTION));

		setContactData(activity, result, poi);
		DialogueUtils.setLocation(activity, result, poi);

		((TextView) result.findViewById(R.id.editCentreType)).setText(
				poi.getArtificialKind().getNameId());

		return result;
	}

	private static View buildCragDialog(AppCompatActivity activity, ViewGroup container,
	                                    GeoNode poi) {
		View result = activity.getLayoutInflater()
				.inflate(R.layout.fragment_dialog_crag, container, false);
		setCragDetails(activity, result, ClimbingInfo.fromTags(poi),
				poi.getKey(ClimbingTags.KEY_DESCRIPTION));
		setClimbingStyle(activity, result, poi);
		DialogueUtils.setLocation(activity, result, poi);

		return result;
	}

	/**
	 * Shows the count of all the routes of a crag or area in the title, by the bookmark star,
	 * "(12)" as on the pins, which are too small there to read it: the count of its Climbing Info,
	 * so all of them while a display filter is on, as the dialog's other counts. Hidden without
	 * one.
	 *
	 * @param routes the routes' count, mapped or tagged; empty for none
	 */
	private static void setTitleRouteCount(View result, String routes) {
		TextView countView = result.findViewById(R.id.textTitleRouteCount);
		if (countView == null) {
			return;
		}
		if (routes == null || routes.isEmpty() || "0".equals(routes)) {
			countView.setVisibility(View.GONE);
			return;
		}
		countView.setText(countView.getContext().getString(R.string.count_in_brackets, routes));
		countView.setVisibility(View.VISIBLE);
	}

	private static void setCragDetails(AppCompatActivity activity, View result,
	                                   ClimbingInfo info, String description) {
		setTitleRouteCount(result, info.routes);
		GradeSystem gradeSystem = GradeSystem.fromString(
				Configs.instance(activity).getString(Configs.ConfigKey.usedGradeSystem));
		String gradeSystemName = activity.getResources().getString(gradeSystem.shortName);

		((TextView) result.findViewById(R.id.editNumRoutes)).setText(info.routes);
		((TextView) result.findViewById(R.id.editMinLength)).setText(
				Globals.getDistanceString(info.minLength));
		((TextView) result.findViewById(R.id.editMaxLength)).setText(
				Globals.getDistanceString(info.maxLength));

		((TextView) result.findViewById(R.id.minGrading)).setText(
				activity.getResources().getString(R.string.min_grade, gradeSystemName));
		((TextView) result.findViewById(R.id.minGradeValueText)).setText(
				gradeSystem.getGrade(info.minGrade));
		GradeViewUtils.styleGradeLabel(result.findViewById(R.id.minGradeValueText),
				Globals.gradeToColorState(info.minGrade).getDefaultColor());
		GradeConversionDialogBuilder.makeClickable(activity,
				result.findViewById(R.id.minGradeValueText), info.minGrade);

		((TextView) result.findViewById(R.id.maxGrading)).setText(
				activity.getResources().getString(R.string.max_grade, gradeSystemName));
		((TextView) result.findViewById(R.id.maxGradeValueText)).setText(
				gradeSystem.getGrade(info.maxGrade));
		GradeViewUtils.styleGradeLabel(result.findViewById(R.id.maxGradeValueText),
				Globals.gradeToColorState(info.maxGrade).getDefaultColor());
		GradeConversionDialogBuilder.makeClickable(activity,
				result.findViewById(R.id.maxGradeValueText), info.maxGrade);

		((TextView) result.findViewById(R.id.editDescription)).setText(description);
	}

	private static View buildUnknownDialog(AppCompatActivity activity, ViewGroup container,
	                                       GeoNode poi) {
		View result = activity.getLayoutInflater()
				.inflate(R.layout.fragment_dialog_unknown, container, false);

		((TextView) result.findViewById(R.id.editDescription)).setText(
				poi.getKey(ClimbingTags.KEY_DESCRIPTION));
		DialogueUtils.setLocation(activity, result, poi);

		TableLayout table = result.findViewById(R.id.tableAllTags);

		int padding = Globals.convertPixelsToDp(5).intValue();
		TableRow.LayoutParams params =
				new TableRow.LayoutParams(TableRow.LayoutParams.WRAP_CONTENT,
						TableRow.LayoutParams.MATCH_PARENT, 1f);

		JSONObject tags = poi.getTags();
		Iterator<String> keyIt = tags.keys();
		while (keyIt.hasNext()) {
			String key = keyIt.next();
			TableRow row = new TableRow(activity);

			TextView item = new TextView(activity);
			item.setText(key);
			item.setBackground(ContextCompat.getDrawable(activity, R.drawable.cell_shape));
			item.setPadding(padding, padding, padding, padding);
			item.setLayoutParams(params);
			row.addView(item);
			item = new TextView(activity);
			item.setText(tags.optString(key));
			item.setBackground(ContextCompat.getDrawable(activity, R.drawable.cell_shape));
			item.setPadding(padding, padding, padding, padding);
			item.setLayoutParams(params);
			row.addView(item);

			table.addView(row);
		}

		return result;
	}

	/**
	 * Names what the climbing feature is part of, see ClimbingParent, on the right of the
	 * climbing info title: a relation with its icon, which opens it, or the country. Runs off the
	 * UI thread.
	 *
	 * @param location     a point of the feature
	 * @param routeCounter counts the relation's routes for its pin, so that a dialogue's load can
	 *                     share what it read with it; null for one reading from the database
	 */
	private static void setClimbingParent(AppCompatActivity activity, View result,
	                                      OsmEntity.EntityOsmType osmType, long osmId,
	                                      GeoNode location,
	                                      @Nullable ClimbingRouteCounter routeCounter) {
		TextView parentText = result.findViewById(R.id.textClimbingParent);
		ImageView parentIcon = result.findViewById(R.id.imageClimbingParent);
		TextView countryText = result.findViewById(R.id.textClimbingCountry);
		if (parentText == null || parentIcon == null || countryText == null) {
			return;
		}

		ClimbingParent parent = ClimbingParent.load(activity, osmType, osmId, location);
		String name = parent.getName(activity);
		if (parent.relation != null) {
			parentText.setText(name);
			parentText.setVisibility(View.VISIBLE);

			// The same pin as on the map, with the route count.
			DisplayableGeoNode parentPin = DataManager.toDisplayableNode(parent.relation,
					routeCounter != null ? routeCounter
							: ClimbingRouteCounter.forDatabase(activity));
			GeoNode center = parentPin.getGeoNode();
			MapCoordinate coordinate = new MapCoordinate(center.decimalLatitude,
					center.decimalLongitude, 0);
			parentIcon.setImageDrawable(new PoiMarkerDrawable(activity, parentPin).getDrawable());
			parentIcon.setContentDescription(name);
			parentIcon.setVisibility(View.VISIBLE);
			parentIcon.setOnClickListener(
					view -> showCollectionInfoDialog(activity, parent.relation, coordinate));
			return;
		}

		if (name.isEmpty()) {
			return;
		}
		countryText.setText(name);
		countryText.setVisibility(View.VISIBLE);
	}

	public static void showCollectionInfoDialog(AppCompatActivity parent,
	                                            OsmCollectionEntity collection,
	                                            MapCoordinate labelCoordinate) {
		showCollectionInfoDialog(parent, collection, labelCoordinate, "");
	}

	/**
	 * @param quickFilter text the members list opens filtered by, empty for all of them
	 */
	private static void showCollectionInfoDialog(AppCompatActivity parent,
	                                             OsmCollectionEntity collection,
	                                             MapCoordinate labelCoordinate,
	                                             String quickFilter) {
		DialogBuilder.showLoadingDialogue(parent,
				parent.getResources().getString(R.string.loading_message), null);
		final AlertDialog alertDialog = DialogBuilder.getNewDialog(parent, true);
		Constants.ASYNC_TASK_EXECUTOR.execute(new UiRelatedTask<Void>() {
			private String errorMessage;
			private View dialogueView;

			@Override
			protected Void doWork() {
				try {
					// The collection's summary reads all of its nodes and nested collections,
					// which its members and their summaries read again.
					DataManager dataManager = new CachedDataManager();
					ClimbingRouteCounter routeCounter =
							ClimbingRouteCounter.forDatabase(parent, dataManager);
					ClimbingRouteCounter.RouteSummary routes = routeCounter.summarize(collection);
					GeoNode relation = ClimbingRouteCounter.pin(collection, labelCoordinate,
							routes);
					List<CollectionMember> members = loadCollectionMembers(parent, collection,
							dataManager, routeCounter);
					dialogueView = buildCollectionDialog(parent, alertDialog.getListView(),
							new CollectionMember(relation, collection, labelCoordinate, routes,
									false),
							members);
					setClimbingParent(parent, dialogueView, collection.osmType,
							collection.osmID, relation, routeCounter);
					Drawable relationIcon = new PoiMarkerDrawable(
							parent, new DisplayableGeoNode(relation)).getDrawable();
					// Crags and areas have their own editor; other relations are left to OSM editors.
					boolean editable = collection.osmType == OsmEntity.EntityOsmType.relation
							&& (collection.entityClimbingType == OsmEntity.EntityClimbingType.crag
							|| collection.entityClimbingType == OsmEntity.EntityClimbingType.area);
					DialogueUtils.buildTitle(parent, dialogueView, relation.osmID,
							!relation.getName().isEmpty() ? relation.getName() : " ",
							relationIcon, relation, collection.osmType.name(), editable);
					LogBookDialogBuilder.buildSection(parent, dialogueView,
							collection.osmType.name(), relation, relationIcon);
					alertDialog.setCancelable(true);
					alertDialog.setCanceledOnTouchOutside(true);
					alertDialog.setView(dialogueView);
				} catch (JSONException exception) {
					errorMessage = parent.getString(
							R.string.exception_message, exception.getMessage());
				}
				return null;
			}

			@Override
			protected void thenDoUiRelatedWork(Void flag) {
				DialogBuilder.dismissLoadingDialogue();
				if (errorMessage != null) {
					DialogBuilder.showErrorDialog(parent, errorMessage, null);
					return;
				}
				if (!quickFilter.isEmpty()) {
					// Set on the UI thread, as it runs the filter over the member views.
					((EditText) dialogueView.findViewById(R.id.editFind)).append(quickFilter);
				}
				alertDialog.create();
				// The filter field takes the focus, but the members are what the user came for.
				alertDialog.getWindow().setSoftInputMode(
						WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
				alertDialog.show();
			}
		});
	}

	public static void showNodeInfoDialog(final AppCompatActivity parent, final GeoNode shown) {
		// The top of a route, and the start of a route relation, leave the details to the route.
		// The top of several routes lists them, for the user to pick one, and so does the start
		// of several, where no pin of one of them was tapped, see RouteWay.Start.
		List<GeoNode> routes = RouteStandIn.routesOf(shown);
		if (routes.size() > 1) {
			ClusterDialogBuilder.showRouteTopDialog(parent, shown, routes);
			return;
		}
		final GeoNode poi = routes.get(0);
		// Ways (e.g. a gym mapped as a building) are shown through a GeoNode too; keep their real
		// OSM type for the links, and don't offer the node editor for them.
		String osmEntityType = poi.jsonNodeInfo.optString(ClimbingTags.KEY_TYPE, "node");
		if (OsmEntity.EntityOsmType.relation.name().equals(osmEntityType)
				&& poi.getNodeType() != OsmEntity.EntityClimbingType.route) {
			// Relations (crags/areas, e.g. from search) get the same dialog as their map label.
			// A route relation gets the route dialog, as any route.
			showRelationInfoDialog(parent, poi);
			return;
		}
		showNodeInfoDialog(parent, poi, osmEntityType, "node".equals(osmEntityType));
	}

	private static void showRelationInfoDialog(final AppCompatActivity parent, final GeoNode poi) {
		Constants.DB_EXECUTOR.execute(new UiRelatedTask<OsmCollectionEntity>() {
			@Override
			protected OsmCollectionEntity doWork() {
				return new DataManager().loadCollection(parent, poi);
			}

			@Override
			protected void thenDoUiRelatedWork(OsmCollectionEntity collection) {
				if (collection == null) {
					showNodeInfoDialog(parent, poi, OsmEntity.EntityOsmType.relation.name(),
							false);
					return;
				}
				showCollectionInfoDialog(parent, collection, new MapCoordinate(
						poi.decimalLatitude, poi.decimalLongitude, poi.elevationMeters));
			}
		});
	}

	private static void showNodeInfoDialog(final AppCompatActivity parent, final GeoNode poi,
	                                       final String osmEntityType, final boolean editable) {
		DialogBuilder.showLoadingDialogue(parent,
				parent.getResources().getString(R.string.loading_message), null);
		final AlertDialog alertDialog = DialogBuilder.getNewDialog(parent, true);

		Constants.ASYNC_TASK_EXECUTOR.execute(new UiRelatedTask<Void>() {
			@Override
			protected Void doWork() {
				alertDialog.setCancelable(true);
				alertDialog.setCanceledOnTouchOutside(true);
				View dialogueView;

				switch (poi.getNodeType()) {
					case route:
						dialogueView = buildRouteDialog(parent, alertDialog.getListView(), poi);
						break;
					case crag:
					case area:
						dialogueView = buildCragDialog(parent, alertDialog.getListView(), poi);
						break;
					case artificial:
						dialogueView =
								buildArtificialDialog(parent, alertDialog.getListView(), poi);
						break;
					case others:
					default:
						dialogueView = buildUnknownDialog(parent, alertDialog.getListView(), poi);
						break;
				}
				try {
					setClimbingParent(parent, dialogueView,
							OsmEntity.EntityOsmType.valueOf(osmEntityType), poi.osmID, poi, null);
				} catch (IllegalArgumentException ignore) {
					// Not an OSM entity type, so not a member of anything.
				}

				Drawable nodeIcon =
						(new PoiMarkerDrawable(parent, new DisplayableGeoNode(poi))).getDrawable();
				DialogueUtils.buildTitle(parent, dialogueView, poi.osmID,
						!poi.getName().isEmpty() ? poi.getName() : " ", nodeIcon, poi,
						osmEntityType, editable);
				LogBookDialogBuilder.buildSection(parent, dialogueView, osmEntityType, poi,
						nodeIcon);

				alertDialog.setView(dialogueView);
				return null;
			}

			@Override
			protected void thenDoUiRelatedWork(Void flag) {
				alertDialog.create();
				alertDialog.show();
				DialogBuilder.dismissLoadingDialogue();
			}
		});
	}

	/**
	 * The values shown in the climbing info section: read from the tags of a POI, or
	 * calculated from the routes of a relation.
	 */
	private record ClimbingInfo(String routes, String minLength, String maxLength, int minGrade,
	                            int maxGrade) {

		private static ClimbingInfo fromTags(GeoNode poi) {
			return new ClimbingInfo(poi.getKey(ClimbingTags.KEY_ROUTES),
					poi.getKey(ClimbingTags.KEY_MIN_LENGTH),
					poi.getKey(ClimbingTags.KEY_MAX_LENGTH),
					poi.getLevelId(ClimbingTags.KEY_GRADE_TAG_MIN),
					poi.getLevelId(ClimbingTags.KEY_GRADE_TAG_MAX));
		}

		private static ClimbingInfo fromRoutes(ClimbingRouteCounter.RouteSummary routes) {
			return new ClimbingInfo(Integer.toString(routes.getRouteCount()),
					lengthToString(routes.getMinLength()), lengthToString(routes.getMaxLength()),
					routes.getMinGrade(), routes.getMaxGrade());
		}

		private static String lengthToString(double length) {
			return Double.isNaN(length) ? "" : Double.toString(length);
		}
	}

	/**
	 * @param grade         easiest grade index of the row, or the unknown grade
	 * @param maxGrade      hardest grade index of the row
	 * @param matchingCount how many of the row's routes match the display filters, all of them
	 *                      while none is on
	 */
	private record GradeRow(String name, int grade, int maxGrade, int count, int matchingCount) {
	}

	/**
	 * @param filteredOut whether the display filters leave the member out, so it fades out and
	 *                    opens nothing, see ClimbingRouteCounter.isFilteredOut; never for the
	 *                    dialog's own relation
	 */
	private record CollectionMember(GeoNode poi, OsmCollectionEntity collection,
	                                MapCoordinate coordinate,
	                                ClimbingRouteCounter.RouteSummary routes,
	                                boolean filteredOut) {

		/**
		 * The name shown for the member, its OSM id when it has none.
		 */
		private String getName() {
			return !poi.getName().isEmpty() ? poi.getName() : Long.toString(poi.osmID);
		}

		/**
		 * @param quickFilter the quick filter of the list the member was picked from, carried
		 *                    over to the member's own list when one of its routes matches it.
		 *                    A member matching only by its own name would list nothing with it.
		 */
		private void showInfo(AppCompatActivity parent, String quickFilter) {
			if (collection == null) {
				showNodeInfoDialog(parent, poi);
			} else if (collection.osmType == OsmEntity.EntityOsmType.relation
					&& collection.entityClimbingType != OsmEntity.EntityClimbingType.route) {
				// A route relation gets the route dialog, below, as any route.
				showCollectionInfoDialog(parent, collection, coordinate,
						hasRouteMatching(quickFilter) ? quickFilter.trim() : "");
			} else {
				showNodeInfoDialog(parent, poi, collection.osmType.name(), false);
			}
		}

		/**
		 * @return whether a contained route has the text in its name, ignoring case and accents
		 */
		private boolean hasRouteMatching(String text) {
			String filter = LogBookFilter.normalize(text.trim());
			if (filter.isEmpty()) {
				return false;
			}
			for (String routeName : routes.getRouteNames()) {
				if (LogBookFilter.normalize(routeName).contains(filter)) {
					return true;
				}
			}
			return false;
		}

		/**
		 * Route count per climbing style, falling back to numeric climbing:&lt;style&gt; tags
		 * (for example climbing:sport=12) when the member contains no mapped routes.
		 */
		private Map<GeoNode.ClimbingStyle, Integer> getStyleCounts() {
			if (routes.getRouteCount() > 0) {
				return routes.getStyleCounts();
			}
			Map<GeoNode.ClimbingStyle, Integer> result =
					new EnumMap<>(GeoNode.ClimbingStyle.class);
			for (GeoNode.ClimbingStyle style : poi.getClimbingStyles()) {
				try {
					int count = Integer.parseInt(poi.getKey(style.tagKey()).trim());
					if (count > 0) {
						result.put(style, count);
					}
				} catch (NumberFormatException ignored) {
					// "yes" and other non-numeric values carry no count.
				}
			}
			return result;
		}
	}
}
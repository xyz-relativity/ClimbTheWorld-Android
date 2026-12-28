package com.climbtheworld.app.activities;

import android.Manifest;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SwitchCompat;

import com.climbtheworld.app.R;
import com.climbtheworld.app.ask.Ask;
import com.climbtheworld.app.configs.Configs;
import com.climbtheworld.app.utils.views.EdgeToEdge;
import com.climbtheworld.app.utils.views.TextViewSwitcher;
import com.climbtheworld.app.utils.views.dialogs.SettingsDialogue;
import com.climbtheworld.app.walkietalkie.Callsigns;
import com.climbtheworld.app.walkietalkie.WalkieTalkiePermissions;
import com.climbtheworld.app.walkietalkie.application.Client;
import com.climbtheworld.app.walkietalkie.application.IUiClientEvent;
import com.climbtheworld.app.walkietalkie.application.WalkietalkieServiceController;
import com.climbtheworld.app.walkietalkie.application.states.HandsfreeState;
import com.climbtheworld.app.walkietalkie.application.states.PushToTalkState;
import com.climbtheworld.app.walkietalkie.transport.wifi.aware.WifiAwareTransport;

import java.util.Collections;
import java.util.List;

import needle.Needle;

public class WalkieTalkieActivity extends AppCompatActivity {
	SwitchCompat handsFree;
	private Configs configs;
	private ListView channelListView;
	private View noBuddiesFound;
	private View missingPermissions;
	private TextView missingBuddies;
	private View missingMicrophone;
	// Whether the walkie-talkie can work on this phone at all.
	private boolean supported;
	// Whether the user has answered the system's permission dialog, on this screen.
	private boolean permissionsAnswered;
	private String callSign;
	private String channel;
	private TextViewSwitcher callSignSwitcher;
	private TextViewSwitcher channelSwitcher;
	private WalkietalkieServiceController serviceController;
	private final BaseAdapter clientListAdapter = new BaseAdapter() {
		@Override
		public int getCount() {
			return getUiClientList().size();
		}

		@Override
		public Object getItem(int position) {
			return getUiClientList().get(position);
		}

		@Override
		public long getItemId(int position) {
			return position;
		}

		@Override
		public View getView(int position, View convertView, ViewGroup parent) {
			if (convertView == null) {
				convertView =
						View.inflate(WalkieTalkieActivity.this,
								R.layout.list_item_intercomm_client,
								null);
			}

			Client client = getUiClientList().get(position);

			ImageView imageIcon = convertView.findViewById(R.id.imageIcon);
			imageIcon.setImageDrawable(
					AppCompatResources.getDrawable(WalkieTalkieActivity.this,
							client.transportClientSet.first().getType().icoRes));
			imageIcon.setColorFilter(
					client.getStatus().color,
					PorterDuff.Mode.MULTIPLY);

			((TextView) convertView.findViewById(R.id.textTypeName)).setText(client.callSign);
			((TextView) convertView.findViewById(R.id.textDistance)).setText(
					client.distanceMeters >= 0 ? client.distanceMeters + "m" : "--");
			((TextView) convertView.findViewById(R.id.textTypeDescription)).setText(
					client.connected ? client.clientUUID.substring(0, 13)
							: getString(R.string.walkie_talkie_connecting));

			return convertView;
		}
	};

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_walkie_talkie);

		EdgeToEdge.padForSystemBars(findViewById(R.id.main));

		supported = WifiAwareTransport.isSupported(this);
		if (supported) {
			askPermissionsAndStart();
		} else {
			// Nothing to ask the user for, nor to start: it would never find anyone.
			findViewById(R.id.messageNotSupported).setVisibility(View.VISIBLE);
		}

		configs = Configs.instance(this);

		handsFree = findViewById(R.id.handsFreeSwitch);
		handsFree.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View view) {
				toggleHandsFree(view);
			}
		});

		findViewById(R.id.ButtonWalkieTalkieMenu).setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View view) {
				SettingsDialogue.showWalkieTalkie(WalkieTalkieActivity.this, () -> initConfigs());
			}
		});

		channelSwitcher = new TextViewSwitcher(this, findViewById(R.id.intercomChannelLayout),
				configs.getString(Configs.ConfigKey.intercomChannel),
				new TextViewSwitcher.ISwitcherCallback() {
					@Override
					public void onChange(String value) {
						configs.setString(Configs.ConfigKey.intercomChannel, value);
						channel = value;
						serviceController.updateConfigs();
					}
				});

		callSignSwitcher = new TextViewSwitcher(this, findViewById(R.id.intercomCallsignLayout),
				configs.getCallsign(),
				new TextViewSwitcher.ISwitcherCallback() {
					@Override
					public void onChange(String value) {
						if (Callsigns.isBlank(value)) {
							// A blank callsign is never sent, see Callsigns: the field shows again
							// the name the others still see.
							callSignSwitcher.setText(callSign);
							return;
						}
						configs.setString(Configs.ConfigKey.intercomCallsign, value);
						callSign = value;
						serviceController.updateConfigs();
					}
				});

		noBuddiesFound = findViewById(R.id.messageNoBuddies);
		missingPermissions = findViewById(R.id.missingPermissions);
		missingBuddies = findViewById(R.id.missingBuddies);
		missingBuddies.setText(WalkieTalkiePermissions.buddiesMessage(Build.VERSION.SDK_INT));
		missingMicrophone = findViewById(R.id.missingMicrophone);
		findViewById(R.id.buttonAppSettings).setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View view) {
				startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
						Uri.fromParts("package", getPackageName(), null)));
			}
		});
		channelListView = findViewById(R.id.listChannelMembers);
		channelListView.setAdapter(clientListAdapter);

		serviceController = new WalkietalkieServiceController(this, configs);
		initConfigs();
	}

	private void askPermissionsAndStart() {
		Ask.on(this)
				.addPermission(Manifest.permission.RECORD_AUDIO,
						R.string.walkie_talkie_audio_permission_rational)
				.addPermission(Manifest.permission.ACCESS_FINE_LOCATION,
						R.string.walkie_talkie_allow_location_rational)
				.addPermission(Manifest.permission.ACCESS_COARSE_LOCATION,
						R.string.walkie_talkie_allow_location_rational)
				.addPermission(Manifest.permission.BLUETOOTH,
						R.string.walkie_talkie_bluetooth_permission_rational)
				.addPermission(Manifest.permission.BLUETOOTH_CONNECT,
						R.string.walkie_talkie_bluetooth_permission_rational)
				.addPermission(Manifest.permission.NEARBY_WIFI_DEVICES)
				.addPermission(Manifest.permission.ACCESS_LOCAL_NETWORK)
				.addPermission(Manifest.permission.ACCESS_WIFI_STATE)
				.addPermission(Manifest.permission.CHANGE_WIFI_STATE)
				.addPermission(Manifest.permission.INTERNET)
				.addPermission(Manifest.permission.MODIFY_AUDIO_SETTINGS).onCompleteListener(
						(granted, denied) -> {
							serviceController.initIntercom(new IUiClientEvent() {
								@Override
								public void notifyClientChange() {
									Needle.onMainThread().execute(new Runnable() {
										@Override
										public void run() {
											clientListAdapter.notifyDataSetChanged();
											updateClientViews();
										}
									});
								}
							});
							// An empty answer is not the user's: Android gives it at once when
							// asked again with its dialog still open, as after a rotation.
							if (granted.length + denied.length > 0) {
								permissionsAnswered = true;
							}
							updateMissingPermissions();
						}).go();
	}

	private void initConfigs() {
		callSign = configs.getCallsign();
		channel = configs.getString(Configs.ConfigKey.intercomChannel);

		refreshUI();
	}

	private void refreshUI() {
		handsFree.setChecked(configs.getBoolean(Configs.ConfigKey.intercomHandsFreeSwitch));
		toggleHandsFree(null);

		callSignSwitcher.setText(callSign);
		channelSwitcher.setText(channel);

		if (serviceController != null) {
			serviceController.updateConfigs();
		}
	}

	/**
	 * Tells the user which permissions are missing and what does not work without them, once they
	 * have answered the system's dialog.
	 */
	private void updateMissingPermissions() {
		boolean canReachBuddies = WalkieTalkiePermissions.canReachBuddies(this);
		boolean canRecord = WalkieTalkiePermissions.canRecord(this);

		missingBuddies.setVisibility(canReachBuddies ? View.GONE : View.VISIBLE);
		missingMicrophone.setVisibility(canRecord ? View.GONE : View.VISIBLE);
		missingPermissions.setVisibility(permissionsAnswered && !(canReachBuddies && canRecord)
				? View.VISIBLE : View.GONE);
		updateClientViews();
	}

	private void updateClientViews() {
		if (getUiClientList().isEmpty()) {
			// Nothing searches for buddies without the permission to find them, or on a phone
			// that cannot.
			noBuddiesFound.setVisibility(
					supported && WalkieTalkiePermissions.canReachBuddies(this)
							? View.VISIBLE : View.GONE);
			channelListView.setVisibility(View.GONE);
		} else {
			noBuddiesFound.setVisibility(View.GONE);
			channelListView.setVisibility(View.VISIBLE);
		}
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		switch (keyCode) {
			case KeyEvent.KEYCODE_HEADSETHOOK:
				handsFree.toggle();
				toggleHandsFree(null);
				return true;
		}
		return super.onKeyDown(keyCode, event);
	}

	@Override
	protected void onStart() {
		serviceController.onStart();
		super.onStart();
	}

	@Override
	protected void onResume() {
		super.onResume();
		// A permission may have been granted in the system settings meanwhile.
		serviceController.retryWithPermissions();
		updateMissingPermissions();
	}

	@Override
	protected void onStop() {
		serviceController.onStop();
		super.onStop();
	}

	@Override
	protected void onDestroy() {
		serviceController.onDestroy(isFinishing());
		super.onDestroy();
	}

	private void toggleHandsFree(View v) {
		configs.setBoolean(Configs.ConfigKey.intercomHandsFreeSwitch, handsFree.isChecked());

		if (handsFree.isChecked()) {
			findViewById(R.id.pushToTalkButton).setVisibility(View.GONE);
			serviceController.setRecordingState(new HandsfreeState(this));
		} else {
			findViewById(R.id.pushToTalkButton).setVisibility(View.VISIBLE);
			serviceController.setRecordingState(new PushToTalkState(this));
		}
	}

	private List<Client> getUiClientList() {
		if (serviceController == null) {
			return Collections.emptyList();
		}

		return serviceController.getUiClientList();
	}
}

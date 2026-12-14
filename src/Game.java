/*
Copyright (c) 2024-2026 Arman Jussupgaliyev

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
import com.mascotcapsule.micro3d.v3.AffineTrans;
import com.mascotcapsule.micro3d.v3.Effect3D;
import com.mascotcapsule.micro3d.v3.FigureLayout;
import com.nokia.mid.ui.DirectGraphics;
import com.nokia.mid.ui.DirectUtils;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.game.GameCanvas;
import javax.microedition.lcdui.game.Sprite;
import javax.microedition.lcdui.game.TiledLayer;
import javax.microedition.m3g.*;
import javax.microedition.rms.RecordStore;
import javax.microedition.rms.RecordStoreException;
import java.io.*;

/** @noinspection DataFlowIssue*/ // gives wrong warnings
public class Game extends GameCanvas implements Runnable, Constants {

	// region Canvas

	static final String[] routineStrings = {
			"",
			"Lights out",
			"Morning Rollcall",
			"Lockdown",
			"Breakfast",
			"Free Period",
			"Lunch",
			"Work Period",
			"Exercise Period",
			"Shower Block",
			"Evening Meal",
			"Evening Free Time",
			"Evening Rollcall",
			"Afternoon Rollcall",
	};

	static final String[] jobStrings = {
			"Unemployed",
			"Laundry",
			"Gardening",
			"Janitor",
			"Woodshop",
			"Metalshop",
			"Kitchen",
			"Deliveries",
			"Tailorshop",
			"Mailman",
			"Librarian",
	};

	static final String[] maps = {
			"Center Perks", "perks",
			"Stalag Flucht", "stalagflucht",
			"Shankton State Pen", "shanktonstatepen",
			"Jungle Compound", "jungle",
			"San Pancho", "sanpancho",
			"HMP Irongate", "irongate",
	};

	String version;
	String build;

	Image buffer;
	Graphics bufferGraphics;
	int[] rgb;
	int[] scaleBuffer;
	int viewWidth, viewHeight;

	Graphics canvasGraphics;
	int canvasWidth, canvasHeight;

	int fps, tps;
	int npcLag;
	long globalCounter;

	boolean paused;
	boolean pausedOverlay;
	boolean mapLoaded;
	boolean wasPaused;
	boolean noTextures;

	float x, y;
	boolean resetCamera;

	Image bgImg;
	float fadeIn, fadeOut;
	float ingameFadeIn, ingameFadeOut;

	static final int STATE_INIT = 0;
	static final int STATE_LOGO = 1;
	static final int STATE_MENU = 2;
	static final int STATE_GAME = 3;
	static final int STATE_PAUSED = 4;
	static final int STATE_SETTINGS = 5;
	static final int STATE_LOADING = 6;
	static final int STATE_ESCAPED = 7;
	static final int STATE_MAP_SELECT = 8;

	int state = STATE_INIT;
	boolean exiting;
	int mapError;

	boolean noScaling = true;
	boolean supportsAlpha;

	// player
	int heat;
	int fatigue;
	int money = 10;
	boolean firePressed, softPressed;
	int keyStates;
	int selectedInventory = -1;
	int lastSelectedInventory = -1;
	int trainingTimer = 0;
	int trainingCooldown = 0;
	int trainingLastKey;
	int trainingRepeats;
	boolean trainingBlocked;
	boolean playerSeenByGuards;
	int progress;
	boolean sendToSolitary;
	boolean inSolitary;
	NPC interactNPC;
	int action = NPC.ACT_NONE;
	int actionTargetX, actionTargetY;
	int actionParam;
	int carryingObject = -1;
	int undergroundLightSize = 1;
	int prevUndergroundLightSize = 1;
	int usedKeySlot = -1;
	int usedContrabandPouch = -1;
	int heatTimer;
	int routineHeatCooldown;
	boolean[] inZones;

	boolean updateInteractFocus;
	boolean hasInteractFocus;
	boolean interactBorder;
	String interactText;
	int interactX, interactY;

	// ui
	int containerOpen = -1;
	NPC inventoryOpen;
	int note = -1;
	int solitaryReason;
	boolean toilet;
	String[] noteText;
	int selectedSlot; // negative is player's inventory
	boolean saveDialog;
	boolean loadDialog;
	boolean quitDialog;
	boolean saveProblem;
	boolean craftingOpen;
	int[] craftSlots = new int[3];
	String craftingMessage;
	NPC profileOpen;
	int profileTab; // 0 - stats, 1 - gift, 2 - shop
	boolean outOfRange; // always false
	int animateHeat;
	int animateItem = -1;
	int animateItemTimer;
	int jobBoardOpen = -1;

	boolean debugFreecam;

	// settings
	int selectedSetting;
	static boolean use3D = false; //USE_M3G;
	static boolean enableShadows = DRAW_SHADOWS;
	static boolean altControls;

	// platform
	static boolean nokiaE6;
	static boolean seP1;
	static boolean dontUseRgbFont;

	int selectedMenu;
	boolean hasSave;

	int selectedMap;

	Game() {
		super(false);
		version = TE.midlet.getAppProperty("MIDlet-Version");
		if (LOGGING) {
			Profiler.initLogs();
			build = TE.midlet.getAppProperty("TE-Build");
		}
		setFullScreenMode(true);

		initBuffer();
	}

	void initBuffer() {
		if (!BUFFER_SCREEN) {
			viewWidth = getWidth();
			viewHeight = getHeight();
			return;
		}
		boolean album = getWidth() > getHeight();
		buffer = Image.createImage(viewWidth = album ? 320 : 240, viewHeight = album ? 240 : 320);
		bufferGraphics = buffer.getGraphics();
	}

	void drawGame() {
		Profiler.beginFrameSection(Profiler.FRAME_RENDER);
		Graphics g = BUFFER_SCREEN ? bufferGraphics : canvasGraphics;

		int w = viewWidth, h = viewHeight;

		if (state == STATE_INIT) {
			g.setColor(0x231F20);
			g.fillRect(0, 0, viewWidth, viewHeight);
			if (noTextures) {
				drawCenteredText(g, "Missing textures", w, h >> 1, FONT_REGULAR);
				return;
			}
			g.drawImage(bgImg, (viewWidth - bgImg.getWidth()) >> 1, (viewHeight - bgImg.getHeight()) >> 1, 0);
			return;
		}

		g.setColor(0);
		g.fillRect(0, 0, w, h);

		if (state == STATE_LOGO) {
			// logo
//			drawText(g, "asdfsdfas", 60, 20);
		} else if (state == STATE_MENU) {
			// title screen
			g.drawImage(bgImg, (viewWidth - bgImg.getWidth()) >> 1, (viewHeight - bgImg.getHeight()) >> 2, 0);
			String s;
			int i = 0;

			fontColor = selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			drawCenteredText(g, "New game", w, h - 80, FONT_REGULAR);
			i++;

			fontColor = hasSave ? selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4 : FONT_COLOR_GREY_23;
			drawCenteredText(g, "Continue", w, h - 60, FONT_REGULAR);
			i++;

			fontColor = selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			drawCenteredText(g, "Settings", w, h - 40, FONT_REGULAR);
			i++;

			fontColor = selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			drawCenteredText(g, "Exit", w, h - 20, FONT_REGULAR);

			fontColor = FONT_COLOR_GREY_7F;
			if (version != null) {
				s = version;
				drawText(g, s, w - textWidth(s, FONT_REGULAR) - 1, 0, FONT_REGULAR);
			}
			if (LOGGING && build != null) {
				s = build;
				drawText(g, s, w - textWidth(s, FONT_REGULAR) - 1, 9, FONT_REGULAR);
			}
		} else if (state == STATE_LOADING) {
			// loading
			fontColor = FONT_COLOR_WHITE;
			String s;
			switch (mapError) {
			case 1:
				s = "Error loading map";
				break;
			case 2:
				s = "Error loading save";
				break;
			case 3:
				s = "Incompatible save";
				break;
			default:
				s = "Loading";
				break;
			}
			drawCenteredText(g, s, w, h >> 1, FONT_REGULAR);
		} else if (state == STATE_PAUSED) {
			// paused
			fontColor = FONT_COLOR_ORANGE;
			String s = "GAME PAUSED";
			int i = 0;
			drawCenteredText(g, s, w, 40, FONT_BOLD);

			int hh = h >> 1;

			fontColor = selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			drawCenteredText(g, "Continue", w, hh - 30, FONT_REGULAR);
			i++;

			fontColor = selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			drawCenteredText(g, "Settings", w, hh - 10, FONT_REGULAR);
			i++;

			fontColor = newGame ? FONT_COLOR_GREY_23 : selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			drawCenteredText(g, "Load", w, hh + 10, FONT_REGULAR);
			i++;

			fontColor = selectedMenu == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			drawCenteredText(g, "Quit", w, hh + 30, FONT_REGULAR);
			i++;

			if (loadDialog) {
				int nw = 165;
				int nh = 80;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x333333);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				// TODO
				fontColor = FONT_COLOR_ORANGE;
				String t = "LOAD GAME";
				drawText(g, t, (w - textWidth(t, FONT_BOLD)) >> 1, (h >> 1) - 30, FONT_BOLD);

				fontColor = FONT_COLOR_WHITE;
				t = "Load game from last wake up?";
				drawText(g, t, (w - textWidth(t, FONT_REGULAR)) >> 1, (h >> 1) - 10, FONT_REGULAR);
				t = "Left soft: Ok, Right soft: Cancel";
				drawText(g, t, (w - textWidth(t, FONT_REGULAR)) >> 1, (h >> 1) + 20, FONT_REGULAR);
			} else if (quitDialog) {
				int nw = 165;
				int nh = 80;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x333333);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				// TODO
				fontColor = FONT_COLOR_ORANGE;
				String t = "QUIT GAME?";
				drawText(g, t, (w - textWidth(t, FONT_BOLD)) >> 1, (h >> 1) - 30, FONT_BOLD);

				fontColor = FONT_COLOR_WHITE;
				t = "All unsaved progress will be lost";
				drawText(g, t, (w - textWidth(t, FONT_REGULAR)) >> 1, (h >> 1) - 10, FONT_REGULAR);
				t = "Left soft: Ok, Right soft: Cancel";
				drawText(g, t, (w - textWidth(t, FONT_REGULAR)) >> 1, (h >> 1) + 20, FONT_REGULAR);
			}
		} else if (state == STATE_SETTINGS) {
			// settings
			int i = 0, x;
			fontColor = FONT_COLOR_ORANGE;
			String s = "SETTINGS";
			drawCenteredText(g, s, w, 20, FONT_BOLD);

			if (!NO_SFX) {
				fontColor = selectedSetting == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
				x = drawText(g, "SFX volume: ", 40, 60, FONT_REGULAR);
				intToCharBuffer(Sound.volumeSfx, 0);
				drawText(g, charBuffer, x, 60, FONT_REGULAR);
				i++;
			}

			fontColor = selectedSetting == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			x = drawText(g, "Music volume: ", 40, 60 + i * 12, FONT_REGULAR);
			intToCharBuffer(Sound.volumeMusic, 0);
			drawText(g, charBuffer, x, 60 + i * 12, FONT_REGULAR);
			i++;

			if (DRAW_SHADOWS && supportsAlpha) {
				fontColor = selectedSetting == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
				x = drawText(g, "Shadows: ", 40, 60 + i * 12, FONT_REGULAR);
				drawText(g, enableShadows ? "On" : "Off", x, 60 + i * 12, FONT_REGULAR);
				i++;
			}

			if (USE_M3G || USE_MASCOT_CAPSULE) {
				fontColor = selectedSetting == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
				x = drawText(g, "Light effects: ", 40, 60 + i * 12, FONT_REGULAR);
				drawText(g, use3D ? "On" : "Off", x, 60 + i * 12, FONT_REGULAR);
				i++;
			}

			fontColor = selectedSetting == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
			x = drawText(g, "Alternative controls: ", 40, 60 + i * 12, FONT_REGULAR);
			drawText(g, altControls ? "On" : "Off", x, 60 + i * 12, FONT_REGULAR);
//			i++;

			fontColor = FONT_COLOR_GREY_7F;
			if (version != null) {
				s = version;
				drawText(g, s, w - textWidth(s, FONT_REGULAR) - 1, 0, FONT_REGULAR);
			}
			if (LOGGING && build != null) {
				s = build;
				drawText(g, s, w - textWidth(s, FONT_REGULAR) - 1, 9, FONT_REGULAR);
			}
		} else if (state == STATE_ESCAPED) {
			// escaped
			fontColor = FONT_COLOR_ORANGE;
			drawCenteredText(g, "ESCAPED",  w, 40, FONT_BOLD);
			fontColor = FONT_COLOR_GREY_B4;

			drawCenteredText(g, "Press any key to exit", w, h - 40, FONT_BOLD);
		} else if (state == STATE_MAP_SELECT) {
			// choose map
			fontColor = FONT_COLOR_ORANGE;
			drawCenteredText(g, "SELECT A PRISON", w, 20, FONT_BOLD);

			int n = maps.length >> 1;
			for (int i = 0; i < n; ++i) {
				fontColor = selectedMap == i ? FONT_COLOR_WHITE : FONT_COLOR_GREY_B4;
				drawCenteredText(g, maps[i << 1], w, 60 + i * 12, FONT_REGULAR);
			}
		} else if (mapLoaded && note != NOTE_SOLITARY) {
			// game
			int x = (int) (this.x + 0.5f), y = (int) (this.y + 0.5f);
			int vw = w, vh = h;
			if (player.layer == LAYER_UNDERGROUND) {
				if ((USE_M3G || USE_MASCOT_CAPSULE) && undergroundLightSize != prevUndergroundLightSize) {
					prevUndergroundLightSize = undergroundLightSize;
					update3DSize = true;
				}
				vw = 64 * undergroundLightSize;
				vh = 64 * undergroundLightSize;
				int ox = (w - vw) / 2;
				int oy = (h - vh) / 2;
				x += ox;
				y += oy;
				g.setClip(ox, oy, vw, vh);
				g.translate(ox, oy);
			}
			int layer = player.layer;
			if (layer == LAYER_ROOF) {
				paintMap(g, x, y, vw, vh, LAYER_GROUND);
			} else if (layer == LAYER_VENT) {
				paintMap(g, x, y, vw, vh, LAYER_GROUND);
			}
			paintMap(g, x, y, vw, vh, layer);
			if (player.climbed) {
				paintMap(g, x, y, vw, vh, LAYER_VENT);
			}

			arrow: {
				if (player.layer != LAYER_GROUND)
					break arrow;
				int zone;
				switch (routine) {
				case SC_LIGHTSOUT:
					zone = ZONE_PLAYER_CELL;
					break;
				case SC_MORNING_ROLLCALL:
				case SC_AFTERNOON_ROLLCALL:
				case SC_EVENING_ROLLCALL:
					zone = ZONE_ROLLCALL;
					break;
				case SC_BREAKFAST:
				case SC_LUNCH:
				case SC_EVENING_MEAL:
					zone = ZONE_CANTEEN;
					break;
				case SC_WORK_PERIOD:
					if (player.job == JOB_UNEMPLOYED) break arrow;
					switch (player.job) {
					case JOB_LAUNDRY:
						zone = ZONE_LAUNDRY;
						break;
					case JOB_KITCHEN:
						zone = ZONE_KITCHEN;
						break;
					case JOB_WOODSHOP:
						zone = ZONE_WOODSHOP;
						break;
					case JOB_METALSHOP:
						zone = ZONE_METALSHOP;
						break;
					case JOB_TAILOR:
						zone = ZONE_TAILORSHOP;
						break;
					case JOB_DELIVERIES:
						zone = ZONE_DELIVERIES;
						break;
					case JOB_JANITOR:
						zone = ZONE_JANITOR;
						break;
					case JOB_GARDENING:
						zone = ZONE_GARDENING;
						break;
					default:
						break arrow;
					}
					break;
				case SC_EXERCISE_PERIOD:
					zone = ZONE_GYM;
					break;
				case SC_SHOWER_BLOCK:
					zone = ZONE_SHOWER;
					break;
				default:
					break arrow;
				}
				if (inZones[zone]) {
					break arrow;
				}
				zone = (zone - 1) << 2;
				int zx = (zones[zone] + zones[zone + 2]) / 2;
				int zy = (zones[zone + 1] + zones[zone + 3]) / 2;

				double r = atan2(zx - player.x - 7, zy - player.y - 7);
				float angle = (float) ((r * 180) / Math.PI);
				if (angle < 0) angle = 360 + angle;
				int i = ((int) (angle * 20 + 10)) / 360;
				if (i > 19) i = 19;
				int sprite = i % 5;
				int rot = i / 5;
				switch (rot) {
				case 0:
					rot = Sprite.TRANS_ROT90;
					break;
				case 1:
					rot = Sprite.TRANS_NONE;
					break;
				case 2:
					rot = Sprite.TRANS_ROT270;
					break;
				case 3:
					rot = Sprite.TRANS_ROT180;
					break;
				}
				g.drawRegion(itemsTexture, TILE_SIZE * 8 + sprite * 16, TILE_SIZE * 12 + ((tickCounter >> 3) & 3) * 16, 16, 16, rot,
						(vw >> 1) - 8 + (int) (Math.sin(r) * 48), (vh >> 1) - 8 + (int) (Math.cos(r) * 48), 0);
			}
		}

		if (ingameFadeIn > 0) {
			g.setColor(0);
			g.fillRect(0, 0, (int) ingameFadeIn, h);
			g.fillRect(w - (int) ingameFadeIn, 0, (w >> 1), h);
		} else if (ingameFadeOut > 0) {
			g.setColor(0);
			g.fillRect(0, 0,  (w >> 1) - (int) ingameFadeOut, h);
			g.fillRect((w >> 1) + (int) ingameFadeOut, 0, w, h);
		}

		Profiler.beginFrameSection(Profiler.FRAME_HUD);

		if (state == STATE_GAME && mapLoaded) {
			// HUD
			{
				fontColor = FONT_COLOR_WHITE;
				int n;
				int x;
				NPC player = this.player;
				char[] s = charBuffer;
				Image fontImg = Game.hudSymbolsTexture;

				// money
				g.drawRegion(fontImg, 90, 0, 9, 11, 0, 4, 2, 0);
				drawNumber(g, money, fontImg, 0, 0, 9, 11, 13, 2);

				// health
				g.drawRegion(fontImg, 90, 11, 9, 11, 0, 3, 14, 0);
				drawNumber(g, player.health, fontImg, 0, 11, 9, 11, 13, 14);

				// heat
				{
					n = intToCharBuffer(heat, 0);
					int bounce = animateHeat;
					int sx = 0, sy = 22, cw = 9, ch = 11, dx = 13, dy = 26;
					for (int i = -1; i <= n; i++) {
						int by = 0;
						if (bounce != 0) {
							by = (int) (Math.sin(bounce / 3.6f + (i + 1) * 1.5f) * 3);
						}
						if (i == -1) {
							g.drawRegion(fontImg, 90, 22, 9, 11, 0, 3, 26 + by, 0);
							continue;
						}
						if (i == n) {
							g.drawRegion(fontImg, 101, 22, 9, 11, 0, dx, 26 + by, 0);
							continue;
						}
						g.drawRegion(fontImg, sx + (s[i] - '0') * cw, sy, cw, ch, 0, dx, dy + by, 0);
						dx += cw;
					}
				}

				// fatigue
				g.drawRegion(fontImg, 90, 33, 9, 11, 0, 3, 38, 0);
				x = drawNumber(g, fatigue, fontImg, 0, 33, 9, 11, 13, 38);
				g.drawRegion(fontImg, 101, 33, 9, 11, 0, x, 38, 0);

				// general debug
				fontImg = Game.markersTexture;
				// fps
				drawNumber(g, fps, fontImg, 0, 9, 5, 7, 0, 55);
				// tps
				drawNumber(g, tps, fontImg, 0, 9, 5, 7, 5*3, 55);
				// used heap
				Runtime r = Runtime.getRuntime();
				drawNumber(g, (int) (r.totalMemory() - r.freeMemory()) / 1024, fontImg, 0, 9, 5, 7, 0, 55+8);

				if (npcLag > 20) {
					drawNumber(g, npcLag, fontImg, 0, 16, 5, 7, 0, 55+8*2);
				}

				// bottom

				{
					g.setColor(0x333333);
					g.fillRect(0, h - 17, w, 17);

//					int bw = w - 22;
//					int bw = w;
//					g.setColor(0);
//					g.fillRect(0, h - 17, bw, 17);
//					g.setColor(0x333333);
//					g.fillRect(2, h - 15, bw - 4, 13);
//					g.setColor(0x535353);
//					g.drawLine(1, h - 15, 1, h - 3);
//					g.drawLine(2, h - 16, bw - 3, h - 16);
//					g.setColor(0x1F1F1F);
//					g.drawLine(bw - 2, h - 15, bw - 2, h - 3);
//					g.drawLine(2, h - 2, bw - 3, h - 2);
				}

				// schedule
				StringBuffer sb = Game.stringBuffer;
				sb.setLength(0);

				putDigitsToCharBuffer(time / 60, 0);
				charBuffer[2] = ':';
				putDigitsToCharBuffer(time % 60, 3);
				charBuffer[5] = ' ';
				charBuffer[6] = '-';
				charBuffer[7] = ' ';

				if (routine == SC_WORK_PERIOD && player.job != 0) {
					sb.append(jobStrings[player.job]);
				} else {
					sb.append(routineStrings[routine]);
				}
				sb.append(" (Day ")
				.append(day + 1)
				.append(')');

				n = sb.length();
				sb.getChars(0, n, charBuffer, 8);
				s[n + 8] = 0;
				fontColor = FONT_COLOR_GREY_23;
				drawText(g, s, 5, h - 14, FONT_REGULAR);
				drawText(g, s, 5, h - 12, FONT_REGULAR);
				drawText(g, s, 4, h - 13, FONT_REGULAR);
				drawText(g, s, 6, h - 13, FONT_REGULAR);
				fontColor = FONT_COLOR_GREY_C0;
				drawText(g, s, 5, h - 13, FONT_REGULAR);

				progressbar:
				{
					int t;
					String a;
					if (player.training) {
						sb.setLength(0);
						a = sb.append(player.gymObject == Objects.TRAINING_TREADMILL ? "Distance: " : "Repeats: ")
								.append(trainingRepeats).toString();
						t = (trainingTimer * 50 * 30) / (40 * TPS);
					} else if (action != NPC.ACT_NONE) {
						switch (action) {
						case NPC.ACT_READING:
							a = "Reading";
							break;
						case NPC.ACT_CLEANING:
							a = "Cleaning";
							break;
						case NPC.ACT_SEARCHING:
							a = "Searching";
							break;
						case NPC.ACT_CHIPPING:
							a = "Chipping";
							break;
						case NPC.ACT_DIGGING:
							a = "Digging";
							break;
						case NPC.ACT_CUTTING:
						case NPC.ACT_CUTTING_VENT:
							a = "Cutting";
							break;
						case NPC.ACT_UNSCREWING:
							a = "Unscrewing";
							break;
						default:
							break progressbar;
						}
						t = (progress * 50) / (TPS * 2);
					} else if (routine == SC_WORK_PERIOD && player.job != JOB_UNEMPLOYED) {
						a = "Job quota";
						t = (player.jobQuota * 50) / MAX_JOB_QUOTA;
					} else {
						break progressbar;
					}

					g.setColor(0x333333);
					g.fillRect(4, h - 42, 67, 23);
					g.setColor(0);
					g.drawRect(4, h - 42, 66, 22);
					g.setColor(0x4E4E4E);
					g.drawRect(11, h - 29, 51, 6);
					g.setColor(0x1D1D1D);
					g.fillRect(12, h - 28, 50, 5);

					fontColor = FONT_COLOR_GREY_C0;
					drawText(g, a, 11, h - 39, FONT_REGULAR);

					g.setColor(0x4172DC);
					if (t > 50) t = 50;
					if (t > 0) g.fillRect(12, h - 28, t, 5);
				}
			}

			// overlays
			if (saveDialog) {
				pausedOverlay = true;

				int nw = 165;
				int nh = 60;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x333333);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				// TODO
				fontColor = FONT_COLOR_WHITE;
				String t = "Would you like to sleep until morning";
				drawText(g, t, (w - textWidth(t, FONT_REGULAR)) >> 1, (h >> 1) - 20, FONT_REGULAR);
				t = "and save your current progress?";
				drawText(g, t, (w - textWidth(t, FONT_REGULAR)) >> 1, (h >> 1) - 10, FONT_REGULAR);
				t = "Left soft: Ok, Right soft: Cancel";
				drawText(g, t, (w - textWidth(t, FONT_REGULAR)) >> 1, (h >> 1) + 10, FONT_REGULAR);
			} else if (saveProblem) {
				pausedOverlay = true;

				int nw = 165;
				int nh = 60;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x333333);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				// TODO
				fontColor = FONT_COLOR_WHITE;
				drawCenteredText(g, "Could not save progress!", w, h >> 1, FONT_REGULAR);
			} else if (note != -1) {
				pausedOverlay = true;

				int nw = Math.min(240, (w * 4) / 5);
				int nh = Math.min(180, (h * 4) / 5);
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0xEBEBEB);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0x000000);
				g.drawRect(nx, ny, nw - 1, nh - 1);
				g.setColor(0xFFFFFE);
				g.drawRect(nx + 1, ny + 1, nw - 3, nh - 3);

				fontColor = FONT_COLOR_DARKBLUE;

				// note messages
				// TODO scrolling on smaller screens
				String[] a = noteText;
				int tx = 9;
				int ty = 16;
				if (a == null) {
					String t;
					switch (note) {
					case NOTE_WELCOME:
						switch (map) {
						case MAP_PERKS:
							t = "Dear ".concat(player.name).concat("\n\nWelcome to Center Perks - the most comfortable low security prison in the county. On behalf of all the staff here we wish you a happy and relaxing visit!\n\nShould you get bored of the complimentary cable TV, we pride ourselves in many other engaging activities around the grounds.");
							break;
						case MAP_STALAGFLUCHT:
							t = "Sent me another one have they?..\n\nListen ".concat(player.name).concat(", I don't have to remind you that Stalag Flucht is famous for housing inmates with a record of escapism, so if you're planning on getting out of this one, think again!\n\nNow get yourself settled in, it's going to be a cold, long winter.");
							break;
						case MAP_SHANKTONSTATEPEN:
							t = "Welcome to Shankton State Pen, your new home for the foreseeable future.\n\nSince I've been warden we've had a few daring escapists among us, but they were promptly scooped back up and punished. No one escapes on my watch, so don't get any ideas!\n\nIf you forget any of the rules around here, the guards batons will be only too glad to remind you!";
							break;
						case MAP_JUNGLE:
							t = "Welcome to the jungle!\n\nSociety has declared you a menace, so we've put you far away from any trace of it.\n\nBefore you even entertain the thought of escaping, let me remind you that even if by some remote chance you make it past the fence, the wall, the perimeter jeeps and the guard checkpoint, there's no surviving out in the wild beyond...";
							break;
						case MAP_SANPANCHO:
							t = "This is the notorious San Pancho, the roughest, toughest and downright nastiest prison south of the border.\n\nThe blistering heat and claustrophobic conditions here turns our inmates angry and violent.\n\nEven the guards daren't enter!";
							break;
						case MAP_IRONGATE:
							t = "Listen here maggot.\n\nYou know why you're here so no point crying about it. Generally feared as the highest security prison ever, HMP Irongate is where you'll live out the rest of your meaningless existence.\n\nEscape you say? Don't make me laugh! The handful of idiots who tried met a watery demise trying to swim off the island. Still, chin up eh?";
							break;
						default:
							t = "";
							break;
						}
						break;
					case NOTE_FIRED:
						t = "Due to your sheer incompetence and inability to reach the quotas we've set, we've taken away your job.\n\nOnce you pull yourself together and decide to try harder you may reapply at the job board.";
						break;
					case NOTE_SOLITARY:
						Sound.playEffect(Sound.SFX_RUMBLE);
						ingameFadeIn = Integer.MAX_VALUE;
						StringBuffer sb = stringBuffer;
						sb.setLength(0);
						sb.append("Nice try ").append(player.name);

						String s = null;
						switch (solitaryReason) {
						case REASON_OUT_OF_CELL:
							s = "\n\nI'm not sure how you got out of your cell but it definitely won't happen again!";
							break;
						case REASON_WALL:
							s = "\n\nMy boys found holes in the walls and we've linked it back to you.";
							break;
						case REASON_TUNNEL:
							s = "\n\nMy boys found evidence of tunnelling and we've linked it back to you.";
							break;
						case REASON_DIRT:
							s = "\n\nMy boys found some tunnel dirt lying around, and traced it back to you.";
							break;
						case REASON_WALL_BLOCK:
							s = "\n\nMy boys found a wall block lying around, and traced it back to you.";
							break;
						case REASON_CONTRABAND:
							s = "\n\nOne of my boys found contraband stashed in your desk during a shakedown.";
							break;
						case REASON_KEY:
							s = "\n\nA prison key's been reported stolen and we've linked it back to you.";
							break;
						case REASON_BACKUP:
							s = "\n\nUnfortunately I had to bring in the cavalry to put an end to your shenanigans.";
							break;
						case REASON_LOCKDOWN:
							s = "\n\nNot sure what you were trying to accomplish but it didn't work!";
							break;
						}
						if (s != null) sb.append(s);

						t = sb.append("\n\nAs punishment I'm placing you in solitary for a few days, hopefully it'll teach you a hard lesson!").toString();
						sb.setLength(0);
						break;
					case NOTE_RIOT:
						t = "Okay ".concat(player.name).concat(", you've made your point!\n\nThe main prison gate is now unlocked as requested, just please.. don't hurt anyone else!");
						break;
					case NOTE_JOB_APPLIED:
						t = "I've stamped your application as approved- welcome to prison industries!\n\nComplete your quota and you'll get paid, fail to meet it and consider yourself fired!";
						break;
					case NOTE_JOB_HIGH_HEAT:
						t = "The cheek of applying for a job while you're in bad standing with the guards!\n\nLearn to respect the basic rules of our fine prison and try again later. Scoot!";
						break;
					case NOTE_JOB_WORK_PERIOD:
						t = "I'm far too busy to be processing requests like this during a work period!\n\nMove along and try again later..";
						break;
					case NOTE_JOB_LOW_INTELLECT:
						// TODO
						t = "You need at least $int intellect to apply for that job, so your application has been declined and filed neatly away down my toilet.\n\nSmarten yourself up boy!";
						break;
					default:
						t = "Error!";
						break;
					}
					a = noteText = getStringArray(noteText = new String[30], t, nw - tx * 2, FONT_REGULAR);
				}
				int n = a.length;
				for (int i = 0; i < n; ++i) {
					if (a[i] == null) break;
					drawText(g, a[i], nx + tx, ny + ty, FONT_REGULAR);
					ty += fontCharHeight[FONT_REGULAR];
				}

				fontColor = FONT_COLOR_GREY_B4;
				drawCenteredText(g, "PRESS FIRE TO CONTINUE", w, ny + nh - 16, FONT_REGULAR);
			} else if (inventoryOpen != null) {
				// looting npc
				pausedOverlay = true;

				int nw = 128;
				int nh = 90;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x333333);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				NPC npc = inventoryOpen;
				int[] inventory = npc.inventory;

				StringBuffer sb = stringBuffer;
				sb.setLength(0);

				fontColor = npc.guard ? FONT_COLOR_LIGHTBLUE : FONT_COLOR_YELLOW;
				if (npc.guard) sb.append("Officer ");
				drawCenteredText(g, sb.append(npc.name).append("'s pockets").toString(), w, ny + 6, FONT_REGULAR);

				int y = ny + 29;
				for (int i = 0; i < 3; ++i) {
					int x = nx + 13 + 22 * i;
					drawItemSlot(g, x, y, inventory[i], selectedSlot == i);
				}
				y = ny + 54;
				for (int i = 0; i < 3; ++i) {
					int x = nx + 13 + 22 * i;
					drawItemSlot(g, x, y, inventory[i + 3], selectedSlot == i + 3);
				}

				drawItemSlot(g, nx + 93, ny + 29, npc.weapon, selectedSlot == 6);
				drawItemSlot(g, nx + 93, ny + 54, npc.outfitItem, selectedSlot == 7);
			} else if (containerOpen != -1) {
				// desk open
				pausedOverlay = true;

				int idx = containerOpen;
				int[] containers = this.containers;

				if (toilet) {
					int nw = 95;
					int nh = 80;
					int nx = (w - nw) >> 1;
					int ny = (h - nh) >> 1;

					g.setColor(0x333333);
					g.fillRect(nx, ny, nw, nh);
					g.setColor(0);
					g.drawRect(nx, ny, nw - 1, nh - 1);

					fontColor = FONT_COLOR_ORANGE;
					drawCenteredText(g, "TOILET", w, ny + 9, FONT_BOLD);

					int y = ny + 26;
					for (int i = 0; i < 3; ++i) {
						int x = nx + 14 + 22 * i;
						drawItemSlot(g, x, y, containers[idx + 3 + i], selectedSlot == i);
					}

					g.setColor(0);
					g.drawRect(nx + 10, ny + 54, 73, 18);
					g.setColor(selectedSlot == -2 ? 0x5787E7 : 0x1F1F1F);
					g.drawRect(nx + 11, ny + 55, 71, 16);
					fontColor = FONT_COLOR_GREY_7F;
					drawCenteredText(g, "FLUSH", w, ny + 59, FONT_REGULAR);
				} else {
					int nw = 120;
					int nh = 110;
					int nx = (w - nw) >> 1;
					int ny = (h - nh) >> 1;

					g.setColor(0x333333);
					g.fillRect(nx, ny, nw, nh);
					g.setColor(0);
					g.drawRect(nx, ny, nw - 1, nh - 1);

					fontColor = FONT_COLOR_GREY_7F;
					// TODO name
					drawCenteredText(g, "Desk", w, ny + 5, FONT_REGULAR);

					int y = ny + 18;
					for (int row = 0; row < 4; ++row) {
						for (int col = 0; col < 5; ++col) {
							int x = nx + 6 + 22 * col;
							int i = (col + row * 5);

							drawItemSlot(g, x, y, containers[idx + 3 + i], selectedSlot == i);
						}
						y += 22;
					}
				}
			} else if (craftingOpen) {
				pausedOverlay = true;

				int nw = 95;
				int nh = 80;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x333333);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				fontColor = FONT_COLOR_ORANGE;
				drawCenteredText(g, "CRAFTING", w, ny + 9, FONT_BOLD);

				int y = ny + 26;
				for (int i = 0; i < 3; ++i) {
					int x = nx + 14 + 22 * i;
					drawItemSlot(g, x, y, craftSlots[i], selectedSlot == i);
				}

				g.setColor(0);
				g.drawRect(nx + 10, ny + 54, 73, 18);
				g.setColor(selectedSlot == -2 ? 0x5787E7 : 0x1F1F1F);
				g.drawRect(nx + 11, ny + 55, 71, 16);
				fontColor = FONT_COLOR_GREY_7F;
				drawCenteredText(g, "CRAFT", w, ny + 59, FONT_REGULAR);

				if (craftingMessage != null) {
					// TODO timer
					fontColor = FONT_COLOR_BLACK;
					int tw = textWidth(craftingMessage, FONT_REGULAR);
					int tx = (w - tw) >> 1, ty = h * 4 / 5;
					g.setColor(0xFFC000);
					g.fillRect(tx - 3, ty - 3, tw + 6, 15);
					g.setColor(0);
					g.drawRect(tx - 3, ty - 3, tw + 6, 15);
					drawText(g, craftingMessage, tx, ty, FONT_REGULAR);
				}
			} else if (profileOpen != null) {
				pausedOverlay = true;
				NPC npc = profileOpen;

				int nw = 120;
				int nh = 124;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x333333);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				if (profileTab == 0) {
					fontColor = npc.guard ? FONT_COLOR_BLUE : npc.ai ? FONT_COLOR_YELLOW : FONT_COLOR_ORANGE;
					drawCenteredText(g, /* npc.guard ? "Officer".concat(npc.name) : */npc.name, w, ny + 7, FONT_REGULAR);
					if (npc.inmate) {
						fontColor = FONT_COLOR_GREY_69;
						drawCenteredText(g, jobStrings[npc.job], w, ny + 15, FONT_REGULAR);
					}

					fontColor = FONT_COLOR_GREY_7F;
					drawText(g, "Strength", nx + 22 - 15, ny + 31, FONT_REGULAR);
					drawText(g, "Speed", nx + 34 - 15, ny + 42, FONT_REGULAR);
					drawText(g, "Intellect", nx + 26 - 15, ny + 53, FONT_REGULAR);
					if (npc.ai) drawText(g, "Opinion", nx + 28 - 15, ny + 64, FONT_REGULAR);

					g.setColor(0x979797);
					g.drawRect(nx + 64 - 15, ny + 33, 61, 6);
					g.drawRect(nx + 64 - 15, ny + 44, 61, 6);
					g.drawRect(nx + 64 - 15, ny + 55, 61, 6);
					if (npc.ai) g.drawRect(nx + 64 - 15, ny + 66, 61, 6);

					g.setColor(0x1F1F1F);
					g.fillRect(nx + 65 - 15, ny + 34, 60, 5);
					g.fillRect(nx + 65 - 15, ny + 45, 60, 5);
					g.fillRect(nx + 65 - 15, ny + 56, 60, 5);
					if (npc.ai) g.fillRect(nx + 65 - 15, ny + 67, 60, 5);

					g.setColor(0x4377E6);
					g.fillRect(nx + 65 - 15, ny + 34, (npc.statStrength * 60) / 100, 5);
					g.fillRect(nx + 65 - 15, ny + 45, (npc.statSpeed * 60) / 100, 5);
					g.fillRect(nx + 65 - 15, ny + 56, (npc.statIntellect * 60) / 100, 5);
					if (npc.ai) g.fillRect(nx + 65 - 15, ny + 67, (npc.statOpinion * 60) / 100, 5);

					drawItemSlot(g, nx + (nw >> 1) - 20 - 15, ny + 85, npc.outfitItem, selectedSlot == 0);
					drawItemSlot(g, nx + (nw >> 1) + 15, ny + 85, npc.weapon, selectedSlot == 1);

					fontColor = FONT_COLOR_GREY_69;
					drawText(g, "outfit", nx + (nw >> 1) - 20 - 15 - 2, ny + 85 + 21, FONT_REGULAR);
					drawText(g, "weapon", nx + (nw >> 1) + 15 - 5, ny + 85 + 21, FONT_REGULAR);
				} else if (profileTab == 1) {
					// TODO gift
				} else if (profileTab == 2) {
					if (!npc.selling) {
						fontColor = FONT_COLOR_RED;
						drawCenteredText(g, "Nothing to sell", w, (h >> 1) - 5, FONT_REGULAR);
					} else {
						int l;
						charBuffer[0] = '$';
						drawItemSlot(g, nx + (nw >> 1) - 20 - 15, ny + 30, npc.sell[0], selectedSlot == 0);
						if (npc.sell[0] != Items.ITEM_NULL) {
							l = intToCharBuffer(npc.sell[1], 1);
							fontColor = FONT_COLOR_GREY_7F;
							drawText(g, charBuffer, nx + (nw >> 1) - 25 - (charsWidth(charBuffer, l, FONT_REGULAR) >> 1), ny + 52, FONT_REGULAR);
						}

						drawItemSlot(g, nx + (nw >> 1) + 15, ny + 30, npc.sell[2], selectedSlot == 1);
						if (npc.sell[2] != Items.ITEM_NULL) {
							l = intToCharBuffer(npc.sell[3], 1);
							fontColor = FONT_COLOR_GREY_7F;
							drawText(g, charBuffer, nx + (nw >> 1) + 25 - (charsWidth(charBuffer, l, FONT_REGULAR) >> 1), ny + 52, FONT_REGULAR);
						}

						drawItemSlot(g, nx + (nw >> 1) - 20 - 15, ny + 70, npc.sell[4], selectedSlot == 2);
						if (npc.sell[4] != Items.ITEM_NULL) {
							l = intToCharBuffer(npc.sell[5], 1);
							fontColor = FONT_COLOR_GREY_7F;
							drawText(g, charBuffer, nx + (nw >> 1) - 25 - (charsWidth(charBuffer, l, FONT_REGULAR) >> 1), ny + 92, FONT_REGULAR);
						}

						drawItemSlot(g, nx + (nw >> 1) + 15, ny + 70, npc.sell[6], selectedSlot == 3);
						if (npc.sell[6] != Items.ITEM_NULL) {
							l = intToCharBuffer(npc.sell[7], 1);
							fontColor = FONT_COLOR_GREY_7F;
							drawText(g, charBuffer, nx + (nw >> 1) + 25 - (charsWidth(charBuffer, l, FONT_REGULAR) >> 1), ny + 92, FONT_REGULAR);
						}
					}
				}

				if (npc.inmate && npc.ai) {
					// TODO tabs
				}
			} else if (jobBoardOpen != -1) {
				pausedOverlay = true;

				int nw = 180;
				int nh = 180;
				int nx = (w - nw) >> 1;
				int ny = (h - nh) >> 1;

				g.setColor(0x7B3323);
				g.fillRect(nx, ny, nw, nh);
				g.setColor(0xEBEBEB);
				g.fillRect(nx + 4, ny + 4, nw - 8, nh - 8);
				g.setColor(0x974B33);
				g.drawRect(nx + 1, ny + 1, nw - 2, nh - 2);
				g.setColor(0x080000);
				g.drawRect(nx + 4, ny + 4, nw - 9, nh - 9);
				g.setColor(0xBBBBBB);
				g.drawRect(nx + 5, ny + 5, nw - 11, nh - 11);
				g.setColor(0);
				g.drawRect(nx, ny, nw - 1, nh - 1);

				fontColor = FONT_COLOR_RED_C0;

				if (jobBoardOpen == 0) {
					drawCenteredText(g, "JOB BOARD", w, ny + 15, FONT_BOLD);

					int[] jobs = this.jobs;
					int n = jobs[0];
					int ty = (nh - n * 18) >> 1;
					StringBuffer sb = stringBuffer;
					int i = 0;
					for (int job = 1; job < COUNT_JOBS; ++job) {
						if ((jobs[job] & JOB_EXISTING_BIT) == 0) continue;
						sb.setLength(0);
						sb.append(jobStrings[job]).append(": ");
						int owner = jobs[job] & JOB_OWNER_MASK;
						if (owner == JOB_UNOCCUPIED) {
							fontColor = FONT_COLOR_GREEN_80;
							sb.append("Vacancy");
						} else if (owner == 0) {
							fontColor = FONT_COLOR_BLUE_0071AA;
							sb.append(player.name);
						} else {
							fontColor = FONT_COLOR_RED_80;
							sb.append(chars[owner].name);
						}
						if (i == selectedSlot) {
							g.setColor(0xFFFFCB);
							g.fillRect(nx + 30, ny + ty, 120, 14);
						}
						g.setColor(0xBBBBBB);
						g.drawRect(nx + 30, ny + ty, 120, 14);
						drawCenteredText(g, sb.toString(), w, ny + ty + 3, FONT_REGULAR);
						ty += 18;
						i++;
					}
				} else {
					String[] a = noteText;
					int ty = 37;
					int tx = 10;
					init: {
						String t;
						switch (jobBoardOpen) {
						case JOB_LAUNDRY:
							drawCenteredText(g, "LAUNDRY POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "Your criminal attitude stinks, and so do your overalls! The only thing I want to smell on you inmates is the fresh scent of justice.\n\nTake dirty outfits from the container in the laundry room and place them into the washers. Once spun, take them out and put them into the clean laundry container.";
							break;
						case JOB_GARDENING:
							drawCenteredText(g, "GARDENER POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "Dream of working in the great outdoors Being at one with nature and all that Then introduce yourself to the weeds plaguing our courtyards.\n\nCollect a hoe from the gardening office and use it to remove weeds around the prison grounds.";
							break;
						case JOB_JANITOR:
							drawCenteredText(g, "JANITOR POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "Clean up your act and clean up our floors whilst you're at it! I want you to make those floors, the foundations of YOUR reform, look their best.\n\nCollect a mop or broom from the janitor office and use it to remove patches of dirt you find around the prison.";
							break;
						case JOB_WOODSHOP:
							drawCenteredText(g, "WOODSHOP POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "Responsibly sourced by us, irresponsibly hammered together by you lot. Our wood shop has found quite the market for our ‘vintage inspired’ furniture. No craftsmanship required, the prison is NOT responsible for splinters.\n\nTake three timbers from the container in the woodshop and craft them into furniture. Place the finished product in the furniture container.";
							break;
						case JOB_METALSHOP:
							drawCenteredText(g, "METALSHOP POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "The automotive industry is booming! The only booming you will hear is the sound of licence plates being pressed. The harder you work, the sooner I get my sporty little convertible.\n\nTake metal sheets from the container in the metalshop and use them on the presses to create license plates. Put the finished plates in the relevant container.";
							break;
						case JOB_KITCHEN:
							drawCenteredText(g, "KITCHEN POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "The inspectors call it hazardous, I call it 'Rustic'. A sense of taste andor smell is not essential. Don’t worry about washing your hands.\n\nTake uncooked food from the freezer in the kitchen and place them in the ovens. Once cooked, take them out and put them on the serving trays in the canteen.";
							break;
						case JOB_DELIVERIES:
							drawCenteredText(g, "DELIVERIES POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "What's inside those boxes isn't of concern to you. I just want them moving UNTAMPERED to where they need to go. \n\nTake packages from the delivery truck and place them in the relevant storage containers.\n";
							break;
						case JOB_TAILOR:
							drawCenteredText(g, "TAILOR POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "As a prison, we are proud of our contract with famous clothing brand 'Adidoodoo' and are determined to meet their need for high quality, hand crafted garments.\n\nTake three pieces of fabric from the container in the tailorshop and craft them into an item of clothing. Place the finished product in the clothing container.\n";
							break;
						case JOB_MAILMAN:
							drawCenteredText(g, "MAILMAN POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "I hate to be the bearer of bad news, which is why I'm asking you to do it for me.\n\nCollect mail from the mailroom and deliver it to the inmates it's addressed to. You can either give it to them personally or leave it ON (not in) their cell desk.";
							break;
						case JOB_LIBRARY:
							drawCenteredText(g, "LIBRARIAN POSITION", w, ny + 15, FONT_BOLD);
							if (a != null) break init;

							t = "You lot accuse the library of being understocked, but I assure you it’s a 'modest' collection of the finest literary works available. Not the inane jumble of expletives and filth you rabble are used to on the outside.\n\nCollect books from the library and deliver them to the inmates they’re addressed to. You can either give it to them personally or leave it ON (not in) their cell desk.";
							break;
						default:
							break init;
						}
						a = noteText = getStringArray(noteText = new String[30], t, nw - tx * 2, FONT_REGULAR);
					}
					fontColor = FONT_COLOR_GREY_23;
					int n = a.length;
					for (int i = 0; i < n; ++i) {
						if (a[i] == null) break;
						drawText(g, a[i], nx + tx, ny + ty, FONT_REGULAR);
						ty += fontCharHeight[FONT_REGULAR];
					}

					fontColor = FONT_COLOR_GREY_B4;
					if (player.job == jobBoardOpen) {
						drawCenteredText(g, "PRESS FIRE TO RESIGN", w, ny + nh - 16, FONT_REGULAR);
					} else if ((jobs[jobBoardOpen] & JOB_OWNER_MASK) == JOB_UNOCCUPIED) {
						drawCenteredText(g, "PRESS FIRE TO APPLY", w, ny + nh - 16, FONT_REGULAR);
					}
				}
			} else {
				pausedOverlay = false;
			}
		}

		if (state == STATE_GAME && mapLoaded) {
			StringBuffer sb = stringBuffer;
			// inventory items
			Image itemsImg = itemsTexture;
			int x = w - 21;
			for (int i = 0; i < 6; ++i) {
				int y = i * 22 + 1;
				int item = player.inventory[i];
				g.setColor(0x434343);
				g.fillRect(x + 1, y + 1, 18, 18);
				g.setColor(selectedInventory == i ? 0x97479B : 0x1D1D1D);
				g.drawRect(x, y, 19, 19);
				if (selectedInventory == i) {
					g.setColor(0x97479B);
					g.drawRect(x, y, 19, 19);

					if (item != Items.ITEM_NULL) {
						String t = getItemName(item);
						int owner = (item & Items.ITEM_OWNER_MASK) >> Items.ITEM_OWNER_SHIFT;
						if (owner != 0) {
							sb.setLength(0);
							t = sb.append(chars[owner].name).append("'s ").append(t).toString();
						} else if (hasDurability(item)) {
							sb.setLength(0);
							t = sb.append(t).append(" (")
									.append((item & Items.ITEM_DURABILITY_MASK) >> Items.ITEM_DURABILITY_SHIFT)
									.append("%)").toString();
						}
						int tw = textWidth(t, FONT_REGULAR);
						fontColor = isIllegal(item) ? FONT_COLOR_RED : FONT_COLOR_GREEN;
						g.setColor(0x212121);
						g.fillRect(x - 9 - tw, y + 2, tw + 6, 15);
						g.setColor(0);
						g.drawRect(x - 9 - tw, y + 2, tw + 6, 15);
						drawText(g, t, x - 6 - tw, y + 5, FONT_REGULAR);
						fontColor = FONT_COLOR_WHITE;
					}
				}
				if (item == Items.ITEM_NULL)
					continue;
				item &= Items.ITEM_ID_MASK;
				if (animateItem == i) {
					if (animateItemTimer >= 30) {
						animateItem = -1;
						animateItemTimer = 0;
					} else {
						animateItemTimer++;
						if (((animateItemTimer >> 2) & 1) != 0) continue;
					}
				}
				g.drawRegion(itemsImg, (item % TILE_SIZE) * TILE_SIZE, (item / TILE_SIZE) * TILE_SIZE, TILE_SIZE, TILE_SIZE, 0, x + 2, y + 2, 0);
			}
		}

		if (PROFILER && state == STATE_GAME) {
			g.setColor(0xABABAB);
			g.fillRect(0, h - 30, 176, 2);
			int t = (int) (Profiler.frameEndRes - Profiler.frameStartRes);

			if (t != 0) {
				int x = 0;
				for (int i = 0; i < Profiler.frameSectionsRes.length; ++i) {
					int sw = (((int) Profiler.frameSectionsRes[i] * 176) / t);
					g.setColor(Profiler.frameColors[i]);
					g.fillRect(x, h - 30, sw, 2);
					x += sw;
				}
			}

			g.setColor(0xABABAB);
			g.fillRect(0, h - 24, 176, 2);
			t = (int) (Profiler.renderEndRes - Profiler.renderStartRes);
			if (t != 0) {
				int x = 0;
				for (int i = 0; i < Profiler.renderSectionsRes.length; ++i) {
					int sw = (((int) Profiler.renderSectionsRes[i] * 176) / t);
					g.setColor(Profiler.renderColors[i]);
					g.fillRect(x, h - 24, sw, 2);
					x += sw;
				}
			}
		}

		if (LOGGING && SCREEN_LOGS) {
			fontColor = FONT_COLOR_WHITE;
			String[] logs = Profiler.logs;
			if (logs != null) {
				for (int i = 0; i < logs.length; ++i) {
					if (logs[i] == null) continue;
					drawText(g, logs[i], 4, i * 10, FONT_REGULAR);
				}
			}
		}

		if (fadeIn > 0) {
			g.setColor(0);
			g.fillRect(0, 0, (int) fadeIn, h);
			g.fillRect(w - (int) fadeIn, 0, (w >> 1), h);
		} else if (fadeOut > 0) {
			g.setColor(0);
			g.fillRect(0, 0,  (w >> 1) - (int) fadeOut, h);
			g.fillRect((w >> 1) + (int) fadeOut, 0, w, h);
		}
	}

	void drawScreen() {
		if (BUFFER_SCREEN && bufferGraphics == null) return;

		Graphics g = canvasGraphics;
		int w = canvasWidth, h = canvasHeight;
		int vw = viewWidth, vh = viewHeight;
		if (g == null || w == 0 || h == 0) {
			canvasGraphics = g = getGraphics();
			canvasWidth = w = getWidth();
			canvasHeight = h = getHeight();
			if (!BUFFER_SCREEN) {
				viewWidth = w;
				viewHeight = h;
			}
			if (USE_M3G || USE_MASCOT_CAPSULE) update3DSize = true;
		}

		if (!BUFFER_SCREEN) {
			drawGame();
		} else if (w == vw && h == vh || noScaling) {
			Profiler.beginFrameSection(Profiler.FRAME_BLIT);
			g.setColor(0);
			g.fillRect(0, 0, w, h);
			g.drawImage(buffer, (w - vw) >> 1, (h - vh) >> 1, 0);
		} else {
			Profiler.beginFrameSection(Profiler.FRAME_BLIT);
			// scaling
			int[] rgb = this.rgb;
			int[] scaleBuffer = this.scaleBuffer;
			if (rgb == null || rgb.length < w * h) {
				this.rgb = rgb = new int[w * h];
			}
			if (scaleBuffer == null || scaleBuffer.length < vw * vh) {
				this.scaleBuffer = scaleBuffer = new int[vw * vh];
			}

			buffer.getRGB(scaleBuffer, 0, vw, 0, 0, vw, vh);
			int YD = (vh / h) * vw - vw;
			int YR = vh % h;
			int XD = vw / w;
			int XR = vw % w;
			int outOffset = 0;
			int inOffset = 0;

			for (int y = h, YE = 0; y > 0; y--) {
				for (int x = w, XE = 0; x > 0; x--) {
					rgb[outOffset++] = scaleBuffer[inOffset];
					inOffset += XD;
					XE += XR;
					if (XE >= w) {
						XE -= w;
						inOffset++;
					}
				}
				inOffset += YD;
				YE += YR;
				if (YE >= h) {
					YE -= h;
					inOffset += vw;
				}
			}
			g.drawRGB(rgb, 0, w, 0, 0, w, h, false);
		}

		Profiler.beginFrameSection(Profiler.FRAME_FLUSH);
		flushGraphics();
	}

	static void drawItemSlot(Graphics g, int x, int y, int item, boolean selected) {
		g.setColor(0x212121);
		g.fillRect(x + 1, y + 1, 18, 18);
		if (selected) {
			g.setColor(0xFFFFFF);
			g.drawRect(x, y, 19, 19);
		} else {
			g.setColor(0x111111);
			g.drawLine(x + 1, y, x + 18, y);
			g.drawLine(x, y + 1, x, y + 18);
			g.setColor(0x606060);
			g.drawLine(x + 1, y + 19, x + 18, y + 19);
			g.drawLine(x + 19, y + 1, x + 19, y + 18);
		}

		if (item != Items.ITEM_NULL) {
			int durability = (item & Items.ITEM_DURABILITY_MASK) >> Items.ITEM_DURABILITY_SHIFT;
			item &= Items.ITEM_ID_MASK;
			g.drawRegion(itemsTexture, (item % TILE_SIZE) * TILE_SIZE, (item / TILE_SIZE) * TILE_SIZE, TILE_SIZE, TILE_SIZE, 0, x + 2, y + 2, 0);

			if (selected) {
				String t = getItemName(item);
				if (hasDurability(item)) {
					StringBuffer sb = stringBuffer;
					sb.setLength(0);
					t = sb.append(t).append(" (").append(durability).append("%)").toString();
				}
				int tw = textWidth(t, FONT_REGULAR);
				fontColor = isIllegal(item) ? FONT_COLOR_RED : FONT_COLOR_GREEN;
				g.setColor(0x212121);
				g.fillRect(x + 8 - (tw >> 1) - 3, y - 18, tw + 6, 15);
				g.setColor(0);
				g.drawRect(x + 8 - (tw >> 1) - 3, y - 18, tw + 6, 15);
				drawText(g, t, x + 8 - (tw >> 1), y - 15, FONT_REGULAR);
				fontColor = FONT_COLOR_WHITE;
			}
		}
	}

	public void keyPressed(int key) {
		super.keyPressed(key);
		try {
			int gameAction = 0;
			try {
				gameAction = getGameAction(key);
			} catch (Exception ignored) {}
			key = mapKey(key);
			if (mapLoaded && state == STATE_GAME && !paused) {
				if (saveDialog) {
					if (key == -6) {
						save = true;
						ingameFadeOut = viewWidth >> 1;
						saveDialog = false;
					} else if (key == -7) {
						saveDialog = false;
					}
				} else if (saveProblem) {
					if (key == -5 || key == -6 || key == -7 || gameAction == FIRE) {
						saveProblem = false;
					}
				} else if (note != -1) {
					if (key == -5 || key == -6 || key == -7 || gameAction == FIRE) {
						// close note
						if (note == NOTE_SOLITARY) {
							note = -1;
							sendToSolitary = true;
						} else {
							Sound.playEffect(SFX_CLOSE);
							note = -1;
						}
						noteText = null;
					}
				} else if (inventoryOpen != null) {
					if (key == -7) {
						inventoryOpen = null;
						selectedSlot = 0;
						selectedInventory = lastSelectedInventory;
					} else if (key == -6) {
						// switch between inventory and container
						if (selectedSlot == -1) {
							selectedSlot = 0;
							selectedInventory = -1;
						} else {
							selectedSlot = -1;
							selectedInventory = 0;
						}
					} else if (!altControls && key >= '1' && key <= '6') {
						// select inventory
						int slot = key - '1';
						if (player.inventory[slot] != Items.ITEM_NULL) {
							selectedSlot = -1;
							selectedInventory = slot;
						} else {
							selectedInventory = -1;
						}
					} else if (key == 'Q' || gameAction == GAME_A) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 5;
						} else if (selectedInventory-- == 0) {
							selectedInventory = 5;
						}
					} else if (key == 'E' || gameAction == GAME_B) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 0;
						} else if (++selectedInventory == 6) {
							selectedInventory = 0;
						}
					} else {
						// container navigation
						switch (gameAction) {
						case UP:
							if (selectedSlot == -1) {
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (selectedSlot == 6) {
								selectedSlot = 7;
							} else if (selectedSlot == 7) {
								selectedSlot = 6;
							} else if (selectedSlot < 3) {
								selectedSlot += 3;
							} else if (selectedSlot < 6) {
								selectedSlot -= 3;
							}
							break;
						case DOWN:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							if (selectedSlot == 6) {
								selectedSlot = 7;
							} else if (selectedSlot == 7) {
								selectedSlot = 6;
							} else if (selectedSlot < 3) {
								selectedSlot += 3;
							} else if (selectedSlot < 6) {
								selectedSlot -= 3;
							}
							break;
						case LEFT:
							if (selectedSlot == -1) {
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (selectedSlot == -2) break;
							if (selectedSlot == 0) {
								selectedSlot = 6;
							} else if (selectedSlot == 3) {
								selectedSlot = 7;
							} else if (selectedSlot == 6) {
								selectedSlot = 2;
							} else if (selectedSlot == 7) {
								selectedSlot = 5;
							} else {
								selectedSlot--;
							}
							break;
						case RIGHT:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							if (selectedSlot == -2) break;
							if (selectedSlot == 2) {
								selectedSlot = 6;
							} else if (selectedSlot == 5) {
								selectedSlot = 7;
							} else if (selectedSlot == 6) {
								selectedSlot = 0;
							} else if (selectedSlot == 7) {
								selectedSlot = 3;
							} else {
								selectedSlot++;
							}
							break;
						case FIRE:
							if (selectedSlot == -1) {
								if (inventoryOpen.addItem(player.inventory[selectedInventory], false)) {
									player.stealing = 2;
									player.inventory[selectedInventory] = Items.ITEM_NULL;
								} else {
									Sound.playEffect(SFX_LOSE);
								}
								break;
							}
							if (selectedSlot == 6) {
								// take weapon
								if (player.addItem(inventoryOpen.weapon, true)) {
									player.stealing = 2;
									inventoryOpen.weapon = Items.ITEM_NULL;
								}
								break;
							}
							if (selectedSlot == 7) {
								// take outfit
								if (player.addItem(inventoryOpen.outfitItem, true)) {
									player.stealing = 2;
									inventoryOpen.outfitItem = Items.ITEM_NULL;
									inventoryOpen.outfitId = -1;
								}
								break;
							}
							if (player.addItem(inventoryOpen.inventory[selectedSlot], true)) {
								player.stealing = 2;
								inventoryOpen.inventory[selectedSlot] = Items.ITEM_NULL;
							}
							break;
						}
					}
				} else if (containerOpen != -1) {
					int slots = toilet ? 3 : 20;
					if (key == -7) {
						// exit
						containerOpen = -1;
						selectedSlot = 0;
						selectedInventory = lastSelectedInventory;
					} else if (key == -6) {
						// switch between inventory and container
						if (selectedSlot == -1) {
							selectedSlot = 0;
							selectedInventory = -1;
						} else {
							selectedSlot = -1;
							selectedInventory = 0;
						}
					} else if (!altControls && key >= '1' && key <= '6') {
						// select inventory
						int slot = key - '1';
						if (player.inventory[slot] != Items.ITEM_NULL) {
							selectedSlot = -1;
							selectedInventory = slot;
						} else {
							selectedInventory = -1;
						}
					} else if (key == 'Q' || gameAction == GAME_A) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 5;
						} else if (selectedInventory-- == 0) {
							selectedInventory = 5;
						}
					} else if (key == 'E' || gameAction == GAME_B) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 0;
						} else if (++selectedInventory == 6) {
							selectedInventory = 0;
						}
					} else {
						// container navigation
						switch (gameAction) {
						case UP:
							if (selectedSlot == -1) {
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (toilet) {
								if (selectedSlot == -2) selectedSlot = 0;
								break;
							}
							if ((selectedSlot = selectedSlot - 5) < 0) {
								selectedSlot += slots;
							}
							break;
						case DOWN:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							if (toilet) {
								selectedSlot = -2;
								break;
							}
							selectedSlot = (selectedSlot + 5) % slots;
							break;
						case LEFT:
							if (selectedSlot == -1) {
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (selectedSlot == -2) break;
							if (selectedSlot-- == 0) {
								selectedSlot = slots - 1;
							}
							break;
						case RIGHT:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							if (selectedSlot == -2) break;
							if (++selectedSlot == slots) {
								selectedSlot = 0;
							}
							break;
						case FIRE:
							if (selectedSlot == -2 && toilet) {
								// flush TODO
								containers[containerOpen + 3] = Items.ITEM_NULL;
								containers[containerOpen + 4] = Items.ITEM_NULL;
								containers[containerOpen + 5] = Items.ITEM_NULL;
								break;
							}
							if (selectedSlot == -1) {
								// if (selectedInventory != -1)
								putItem(containerOpen, selectedInventory);
								break;
							}
							takeItem(containerOpen, selectedSlot);
							break;
						}
					}
				} else if (craftingOpen) {
					final int slots = 3;
					if (key == -7) {
						// exit
						craftingOpen = false;
						craftingMessage = null;
						selectedSlot = 0;
						selectedInventory = lastSelectedInventory;
						for (int i = 0; i < slots; i++) {
							if (craftSlots[i] == Items.ITEM_NULL) continue;
							player.addItem(craftSlots[i], false);
							craftSlots[i] = Items.ITEM_NULL;
						}
					} else if (key == -6) {
						// switch between inventory and container
						if (selectedSlot == -1) {
							selectedSlot = 0;
							selectedInventory = -1;
						} else {
							selectedSlot = -1;
							selectedInventory = 0;
						}
					} else if (!altControls && key >= '1' && key <= '6') {
						// select inventory
						int slot = key - '1';
						if (player.inventory[slot] != Items.ITEM_NULL) {
							selectedSlot = -1;
							selectedInventory = slot;
						} else {
							selectedInventory = -1;
						}
					} else if (key == 'Q' || gameAction == GAME_A) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 5;
						} else if (selectedInventory-- == 0) {
							selectedInventory = 5;
						}
					} else if (key == 'E' || gameAction == GAME_B) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 0;
						} else if (++selectedInventory == 6) {
							selectedInventory = 0;
						}
					} else {
						// container navigation
						switch (gameAction) {
						case UP:
							if (selectedSlot == -1) {
								//noinspection UnusedAssignment
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (selectedSlot == -2) selectedSlot = 0;
							break;
						case DOWN:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							selectedSlot = -2;
							break;
						case LEFT:
							if (selectedSlot == -1) {
								//noinspection UnusedAssignment
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (selectedSlot == -2) break;
							//noinspection UnusedAssignment
							if (selectedSlot-- == 0) {
								selectedSlot = slots - 1;
							}
							break;
						case RIGHT:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							if (selectedSlot == -2) break;
							if (++selectedSlot == slots) {
								selectedSlot = 0;
							}
							break;
						case FIRE:
							if (selectedSlot == -2) {
								int r = craft();
								if (r == -1) {
									Sound.playEffect(Constants.SFX_LOSE);
									craftingMessage = "Nothing happens";
								} else if (r < 0) {
									Sound.playEffect(Constants.SFX_LOSE);
									StringBuffer sb = stringBuffer;
									sb.setLength(0);
									craftingMessage = sb.append("You need ").append(-player.statIntellect - r).append(" more INT to craft that").toString();
								} else if (!player.addItem(r | Items.ITEM_DEFAULT_DURABILITY, false)) {
									Sound.playEffect(Constants.SFX_LOSE);
									craftingMessage = "Inventory full";
								} else {
									Sound.playEffect(Constants.SFX_ACCOLADE);
									for (int i = 0; i < 3; ++i) {
										int item = craftSlots[i] & Items.ITEM_ID_MASK;
										if (item == Items.CELL_KEY || item == Items.STAFF_KEY
												|| item == Items.ENTRANCE_KEY || item == Items.UTILITY_KEY
												|| item == Items.WORK_KEY) {
											continue;
										}
										craftSlots[i] = Items.ITEM_NULL;
									}
									craftingMessage = null;
								}
								break;
							}
							if (selectedSlot == -1) {
								int slot = selectedInventory;
								if (slot == -1) break;
								int item = player.inventory[slot];
								if (item == Items.ITEM_NULL) break;

								put: {
									for (int i = 0; i < slots; ++i) {
										if (craftSlots[i] == Items.ITEM_NULL) {
											craftSlots[i] = item;
											player.inventory[slot] = Items.ITEM_NULL;
											break put;
										}
									}
									Sound.playEffect(Sound.SFX_LOSE);
								}
								break;
							}
							if (player.addItem(craftSlots[selectedSlot], true)) {
								craftSlots[selectedSlot] = Items.ITEM_NULL;
								break;
							}
							break;
						}
					}
				} else if (profileOpen != null) {
					// TODO
					if (key == -7) {
						profileOpen = null;
						profileTab = 0;
						selectedSlot = 0;
						selectedInventory = lastSelectedInventory;
					} else if (key == -6) {
						// switch between inventory and container
						if (selectedSlot == -1) {
							selectedSlot = 0;
							selectedInventory = -1;
						} else {
							selectedSlot = -1;
							selectedInventory = 0;
						}
					} else if (!altControls && key >= '1' && key <= '6') {
						// select inventory
						int slot = key - '1';
						if (player.inventory[slot] != Items.ITEM_NULL) {
							selectedSlot = -1;
							selectedInventory = slot;
						} else {
							selectedInventory = -1;
						}
					} else if (key == 'Q' || gameAction == GAME_A) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 5;
						} else if (selectedInventory-- == 0) {
							selectedInventory = 5;
						}
					} else if (key == 'E' || gameAction == GAME_B) {
						selectedSlot = -1;
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 0;
						} else if (++selectedInventory == 6) {
							selectedInventory = 0;
						}
					} else {
						switch (gameAction) {
						case UP:
							if (selectedSlot == -1) {
								//noinspection UnusedAssignment
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (profileTab == 2) {
								if (selectedSlot == 0 || selectedSlot == 1 || !profileOpen.selling) {
//									profileTab = 1; // TODO
									profileTab = 0;
									selectedSlot = 0;
								} else {
									selectedSlot -= 2;
								}
							} else if (profileTab == 1) {
								profileTab = 0;
							}
							break;
						case DOWN:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							if (profileOpen.inmate && profileOpen.ai) {
								if (profileTab == 0) {
//									profileTab = 1; // TODO
									profileTab = 2;
									selectedSlot = 0;
								} else if (profileTab == 1) {
									profileTab = 2;
									selectedSlot = 0;
								} else if (profileTab == 2 && (selectedSlot == 0 || selectedSlot == 1) && profileOpen.selling) {
									selectedSlot += 2;
								}
							}
							break;
						case LEFT:
							if (selectedSlot == -1) {
								//noinspection UnusedAssignment
								if (selectedInventory-- == 0) {
									selectedInventory = 5;
								}
								break;
							}
							if (selectedSlot == -2) break;
							if (profileTab == 0) {
								selectedSlot = selectedSlot == 0 ? 1 : 0;
							} else if (profileTab == 2) {
								if (selectedSlot == 1) {
									selectedSlot = 0;
								} else if (selectedSlot == 3) {
									selectedSlot = 2;
								}
							}
							break;
						case RIGHT:
							if (selectedSlot == -1) {
								if (++selectedInventory == 6) {
									selectedInventory = 0;
								}
								break;
							}
							if (profileTab == 0) {
								selectedSlot = selectedSlot == 0 ? 1 : 0;
							} else if (profileTab == 2) {
								if (selectedSlot == 0) {
									selectedSlot = 1;
								} else if (selectedSlot == 2) {
									selectedSlot = 3;
								}
							}
							break;
						case FIRE:
							if (selectedSlot == -1) {
								int item;
								if (selectedInventory == -1 || (item = player.inventory[selectedInventory]) == Items.ITEM_NULL)
									break;
								if (!profileOpen.ai && profileTab == 0) {
									// equip
									if (getItemAttack(item) != 0 && player.weapon == Items.ITEM_NULL) {
										player.weapon = item;
										player.inventory[selectedInventory] = Items.ITEM_NULL;
										break;
									}
									if (player.outfitItem == Items.ITEM_NULL) {
										switch (item & Items.ITEM_ID_MASK) {
										case Items.INMATE_OUTFIT:
										case Items.CUSHIONED_INMATE_OUTFIT:
										case Items.PADDED_INMATE_OUTFIT:
										case Items.PLATED_INMATE_OUTFIT:
										case Items.GUARD_OUTFIT:
											player.outfitId = (item & Items.ITEM_ID_MASK) == Items.GUARD_OUTFIT ? Textures.OUTFIT_GUARD : Textures.OUTFIT_INMATE;
											player.outfitItem = item;
											player.inventory[selectedInventory] = Items.ITEM_NULL;
											break;
										}
										break;
									}
								} else if (profileTab == 1 && !outOfRange) {
									// TODO gift
								}
								break;
							}
							if (profileTab == 0 && !profileOpen.ai) {
								if (selectedSlot == 0) {
									if (player.outfitItem != Items.ITEM_NULL && player.addItem(player.outfitItem, true)) {
										player.outfitItem = Items.ITEM_NULL;
										player.outfitId = -1;
									}
								} else if (selectedSlot == 1) {
									if (player.weapon != Items.ITEM_NULL && player.addItem(player.weapon, true)) {
										player.weapon = Items.ITEM_NULL;
									}
								}
							}
							if (outOfRange) break;
							if (profileTab == 1) {
								if (selectedSlot == -2) {
									// TODO gift
								}
								break;
							}
							if (profileTab == 2 && profileOpen.selling) {
								// TODO buy
								int item = profileOpen.sell[selectedSlot << 1];
								if (item == Items.ITEM_NULL) break;

								int cost = profileOpen.sell[(selectedSlot << 1) | 1];
								if (money < cost) {
									Sound.playEffect(Sound.SFX_LOSE);
									break;
								}
								if (player.addItem(item, true)) {
									money -= cost;
									profileOpen.sell[selectedSlot << 1] = Items.ITEM_NULL;
									Sound.playEffect(Sound.SFX_BUY);
								}
								break;
							}
						}
					}
				} else if (jobBoardOpen != -1) {
					if (key == -7) {
						if (jobBoardOpen == 0) {
							jobBoardOpen = -1;
						} else {
							jobBoardOpen = 0;
						}
						noteText = null;
					} else if (jobBoardOpen == 0) {
						if (gameAction == UP) {
							if (--selectedSlot == -1) {
								selectedSlot = jobs[0] - 1;
							}
						} else if (gameAction == DOWN) {
							if (++selectedSlot == jobs[0]) {
								selectedSlot = 0;
							}
						} else if (gameAction == FIRE) {
							int i = 0;
							for (int job = 1; job < COUNT_JOBS; ++job) {
								if ((jobs[job] & JOB_EXISTING_BIT) == 0) continue;
								if (selectedSlot == i) {
									jobBoardOpen = job;
									break;
								}
								i++;
							}
						}
					} else if (gameAction == FIRE) {
						if (jobBoardOpen == player.job) {
							// resign
							jobBoardOpen = 0;
							jobs[player.job] = JOB_EXISTING_BIT | JOB_UNOCCUPIED;
							player.job = JOB_UNEMPLOYED;
						} else if ((jobs[jobBoardOpen] & JOB_OWNER_MASK) == JOB_UNOCCUPIED) {
							// apply
							noteText = null;
							if (heat >= 50) {
								note = NOTE_JOB_HIGH_HEAT;
							} else if (routine == SC_WORK_PERIOD) {
								note = NOTE_JOB_WORK_PERIOD;
							} else {
								int intellect = 1; // TODO
								if (player.statIntellect < intellect) {
									note = NOTE_JOB_LOW_INTELLECT;
								} else {
									if (player.job != JOB_UNEMPLOYED) {
										jobs[player.job] = JOB_EXISTING_BIT | JOB_UNOCCUPIED;
									}
									jobs[player.job = jobBoardOpen] = JOB_EXISTING_BIT | player.id;
									note = NOTE_JOB_APPLIED;
									jobBoardOpen = 0;
								}
							}
						}
					}
				} else if (!pausedOverlay) {
					if (key == -6) {
						softPressed = true;
					} else if (key == -7) {
						paused = true;
						state = STATE_PAUSED;
						selectedMenu = 0;
//						action = NPC.ACT_NONE;
//						progress = 0;
					} else if (altControls) {
						try {
							switch (gameAction) {
							case UP:
								keyStates |= UP_PRESSED;
								break;
							case DOWN:
								keyStates |= DOWN_PRESSED;
								break;
							case LEFT:
								keyStates |= LEFT_PRESSED;
								break;
							case RIGHT:
								keyStates |= RIGHT_PRESSED;
								break;
							case FIRE:
								firePressed = true;
								keyStates |= FIRE_PRESSED;
								break;
							case GAME_A:
							case GAME_B:
								if (player.training) {
									if (fatigue >= 100) {
										Sound.playEffect(Sound.SFX_LOSE);
										player.dialog = "You are too fatigued";
										player.dialogTimer = TPS * 2;
									} else if (!trainingBlocked) {
										if (key != trainingLastKey) {
											final int t = (4 * TPS) / 30;
											trainingTimer += player.gymObject == Objects.TRAINING_TREADMILL ? t : t * 2;
										}
										trainingLastKey = key;
									}
								// scroll through inventory slots
								} else if (gameAction == GAME_A) {
									if (selectedInventory == -1) {
										selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 5;
									} else if (selectedInventory-- == 0) {
										selectedInventory = 5;
									}
									updateInteractFocus = true;
								} else /*if (gameAction == GAME_B)*/ {
									if (selectedInventory == -1) {
										selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 0;
									} else if (++selectedInventory == 6) {
										selectedInventory = 0;
									}
									updateInteractFocus = true;
								}
								break;
							case GAME_C:
								// profile
								profileOpen = player;
								profileTab = 0;
								lastSelectedInventory = selectedInventory;
								selectedInventory = 0;
								selectedSlot = -1;
								break;
							case GAME_D:
								// crafting
								craftingOpen = true;
								lastSelectedInventory = selectedInventory;
								selectedInventory = 0;
								selectedSlot = -1;
								break;
							}
						} catch (Exception ignored) {}
					} else if (key == '7' || key == 'Z') {
						// profile
						profileOpen = player;
						profileTab = 0;
						lastSelectedInventory = selectedInventory;
						selectedInventory = 0;
						selectedSlot = -1;
					} else if (key == '8' || key == 'X') {
						// TODO journal
					} else if (key == '9' || key == 'C') {
						// crafting
						craftingOpen = true;
						lastSelectedInventory = selectedInventory;
						selectedInventory = 0;
						selectedSlot = -1;
					} else if (player.training && (key == '1' || key == '3'
							|| key == 'Q' || key == 'E')) {
						if (fatigue >= 100) {
							Sound.playEffect(Sound.SFX_LOSE);
							player.dialog = "You are too fatigued";
							player.dialogTimer = TPS * 2;
						} else if (!trainingBlocked) {
							if (key != trainingLastKey) {
								final int t = (4 * TPS) / 30;
								trainingTimer += player.gymObject == Objects.TRAINING_TREADMILL ? t : t * 2;
							}
							trainingLastKey = key;
						}
					} else if (key >= '1' && key <= '6') {
						// select inventory
						int slot = key - '1';
						if (player.inventory[slot] != Items.ITEM_NULL) {
							selectedInventory = slot;
						} else {
							selectedInventory = -1;
						}
						updateInteractFocus = true;
//					} else if (!(key >= '0' && key <= '9')) {
//						switch (gameAction) {
//						case UP:
//							keyStates |= UP_PRESSED;
//							break;
//						case DOWN:
//							keyStates |= DOWN_PRESSED;
//							break;
//						case LEFT:
//							keyStates |= LEFT_PRESSED;
//							break;
//						case RIGHT:
//							keyStates |= RIGHT_PRESSED;
//							break;
//						case FIRE:
//							firePressed = true;
//							keyStates |= FIRE_PRESSED;
//							break;
//						}
					} else if(key == 'Q') {
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 5;
						} else if (selectedInventory-- == 0) {
							selectedInventory = 5;
						}
						updateInteractFocus = true;
					} else if (key == 'E') {
						if (selectedInventory == -1) {
							selectedInventory = lastSelectedInventory != -1 ? lastSelectedInventory : 0;
						} else if (++selectedInventory == 6) {
							selectedInventory = 0;
						}
						updateInteractFocus = true;
					} else {
//						// dpad
						switch (key) {
						case -1:
						case 'W':
							keyStates |= UP_PRESSED;
							break;
						case -2:
						case 'S':
							keyStates |= DOWN_PRESSED;
							break;
						case -3:
						case 'A':
							keyStates |= LEFT_PRESSED;
							break;
						case -4:
						case 'D':
							keyStates |= RIGHT_PRESSED;
							break;
						case -5:
							firePressed = true;
							keyStates |= FIRE_PRESSED;
							break;
						}
					}
				}
			} else if (state == STATE_MENU) {
				if (gameAction == UP) {
					if (selectedMenu-- == 0)
						selectedMenu = 3;
					else if (selectedMenu == 1 && !hasSave)
						selectedMenu = 0;
				} else if (gameAction == DOWN) {
					if (++selectedMenu == 4)
						selectedMenu = 0;
					else if (selectedMenu == 1 && !hasSave)
						selectedMenu = 2;
				} else if (gameAction == FIRE) {
					mapError = 0;
					if (selectedMenu == 0) {
						state = STATE_MAP_SELECT;
					} else if (selectedMenu == 1) {
						newGame = false;
						state = STATE_LOADING;
					} else if (selectedMenu == 2) {
						state = STATE_SETTINGS;
					} else if (selectedMenu == 3) {
						Sound.stopMusic();
						fadeOut = viewWidth >> 1;
						exiting = true;
					}
				} else if (key == -7) {
					Sound.stopMusic();
					fadeOut = viewWidth >> 1;
					exiting = true;
				}
			} else if (state == STATE_SETTINGS) {
				int numSettings = 0;
				if (!NO_SFX) numSettings++;
				numSettings++; // music volume
				if (DRAW_SHADOWS && supportsAlpha) numSettings++;
				if (USE_M3G || USE_MASCOT_CAPSULE) numSettings++;
				numSettings++; // alt controls

				if (gameAction == UP) {
					if (selectedSetting-- == 0)
						selectedSetting = numSettings - 1;
				} else if (gameAction == DOWN) {
					if (++selectedSetting == numSettings)
						selectedSetting = 0;
				} else if (gameAction == FIRE || gameAction == LEFT || gameAction == RIGHT) {
					set: {
						int i = selectedSetting;
						if (!NO_SFX) {
							if (i == 0) {
								int v = Sound.volumeSfx;
								if (gameAction == LEFT) {
									if ((v -= 5) < 0) v = 0;
								} else if (gameAction == RIGHT) {
									if ((v += 5) > 100) v = 100;
								}
								Sound.setEffectVolume(v);
								Sound.stopEffect();
								Sound.playEffect(SFX_BUY);
								break set;
							}
							i--;
						}

						if (i == 0) {
							int v = Sound.volumeMusic;
							if (gameAction == LEFT) {
								if ((v -= 5) < 0) v = 0;
							} else if (gameAction == RIGHT) {
								if ((v += 5) > 100) v = 100;
							}
							Sound.setMusicVolume(v);
							break set;
						}
						i--;

						if (DRAW_SHADOWS && supportsAlpha) {
							if (i == 0) {
								enableShadows = !enableShadows;
								break set;
							}
							i--;
						}

						if (USE_M3G || USE_MASCOT_CAPSULE) {
							if (i == 0) {
								use3D = !use3D;
								break set;
							}
							i--;
						}

						if (i == 0) {
							altControls = !altControls;
//							break set;
						}
//						i--;
					}
				} else if (key == -6 || key == -7) {
					writeConfig();
					state = mapLoaded ? STATE_PAUSED : STATE_MENU;
				}
			} else if (state == STATE_PAUSED) {
				if (loadDialog) {
					loadDialog = false;
					if (key == -6) {
						// TODO
						newGame = false;
						state = STATE_LOADING;
					}
				} else if (quitDialog) {
					quitDialog = false;
					if (key == -6) {
						// TODO
						unloadMapTextures();
						mapLoaded = false;

						Sound.playEffect(Sound.SFX_RUMBLE);
						Sound.playMusic(Sound.MUSIC_THEME);
						bgImg = Image.createImage("/title.png");
						fadeIn = viewWidth >> 1;
						state = STATE_MENU;
						selectedMenu = 0;
					}
				} else {
					if (gameAction == UP) {
						if (selectedMenu-- == 0)
							selectedMenu = 3;
						else if (selectedMenu == 2 && newGame)
							selectedMenu = 1;
					} else if (gameAction == DOWN) {
						if (++selectedMenu == 4)
							selectedMenu = 0;
						else if (selectedMenu == 2 && newGame)
							selectedMenu = 3;
					} else if (gameAction == FIRE) {
						mapError = 0;
						if (selectedMenu == 0) {
							paused = false;
							state = STATE_GAME;
						} else if (selectedMenu == 1) {
							state = STATE_SETTINGS;
						} else if (selectedMenu == 2) {
							loadDialog = true;
						} else if (selectedMenu == 3) {
							quitDialog = true;
						}
					} else if (key == -7) {
						paused = false;
						state = STATE_GAME;
					}
				}
			} else if (state == STATE_MAP_SELECT) {
				int n = maps.length >> 1;
				if (gameAction == UP) {
					if (--selectedMap == -1) selectedMap = n - 1;
				} else if (gameAction == DOWN) {
					if (++selectedMap == n) selectedMap = 0;
				} else if (gameAction == FIRE) {
					newGame = true;
					file = "/map_".concat(maps[(selectedMap << 1) | 1]);
					state = STATE_LOADING;
				} else if (key == -7) {
					state = STATE_MENU;
				}
			} else if (state == STATE_ESCAPED) {
				// TODO
				unloadMapTextures();
				mapLoaded = false;

				Sound.playEffect(Sound.SFX_RUMBLE);
				Sound.playMusic(Sound.MUSIC_THEME);
				bgImg = Image.createImage("/title.png");
				fadeIn = viewWidth >> 1;
				state = STATE_MENU;
				selectedMenu = 0;
			}
			if (!altControls) {
				if (key == '#' && mapLoaded) {
					// debug time skip
					time = ((time / 60 + 1) * 60) - 1;
					playerWasOnRollcall = true;
					playerWasOnMeal = true;
					playerWasOnExcercise = true;
					playerWasOnShowers = true;
				}
				if (key == '*' && mapLoaded) {
					// cheat
					fatigue = 0;
					money += 50;
					player.health = 50;
					heat = 0;

					player.statSpeed = 100;
					player.statStrength = 100;
					player.statIntellect = 100;

					player.outfitItem = Items.PADDED_INMATE_OUTFIT | Items.ITEM_DEFAULT_DURABILITY;
					player.weapon = Items.NUNCHUKS | Items.ITEM_DEFAULT_DURABILITY;

					if (player.layer == LAYER_UNDERGROUND) {
						player.layer = LAYER_GROUND;
					} else {
						player.layer = LAYER_UNDERGROUND;
					}
					resetCamera = true;

					player.inventory[0] = Items.ROLL_OF_DUCT_TAPE | Items.ITEM_DEFAULT_DURABILITY;
					player.inventory[1] = Items.LENGTH_OF_ROPE | Items.ITEM_DEFAULT_DURABILITY;

//					int desk = player.desk;
//					containers[3 + desk + 4] = Items.GUARD_OUTFIT | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 5] = Items.PLASTIC_CELL_KEY | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 6] = Items.PLASTIC_STAFF_KEY | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 7] = Items.DURABLE_CONTRABAND_POUCH | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 8] = Items.JAR_OF_INK | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 9] = Items.EXOTIC_FEATHER | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 10] = Items.MULTITOOL | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 11] = Items.POSTER | Items.ITEM_DEFAULT_DURABILITY;
//					containers[3 + desk + 12] = Items.POSTER | Items.ITEM_DEFAULT_DURABILITY;

//					player.inventory[0] = Items.GRAPPLING_HOOK | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[1] = Items.LENGTH_OF_ROPE | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[2] = Items.SHEET_ROPE | Items.ITEM_DEFAULT_DURABILITY;
//					player.layer = LAYER_ROOF;
//					player.outfitItem = Items.GUARD_OUTFIT | Items.ITEM_DEFAULT_DURABILITY;
//					player.outfitId = Textures.OUTFIT_GUARD;


//					player.inventory[2] = Items.ID_PAPERS;
//					player.inventory[3] = Items.UNSIGNED_ID_PAPERS;

//					player.inventory[1] = Items.POSTER | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[2] = Items.POWERED_SCREWDRIVER | Items.ITEM_DEFAULT_DURABILITY;
//
//					player.inventory[3] = Items.STURDY_CUTTERS | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[4] = Items.FAKE_VENT_COVER | Items.ITEM_DEFAULT_DURABILITY;

//					player.inventory[1] = Items.LIGHTWEIGHT_PICKAXE | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[2] = Items.LIGHTWEIGHT_SHOVEL | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[3] = Items.LIGHTWEIGHT_CUTTERS | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[4] = Items.SCREWDRIVER | Items.ITEM_DEFAULT_DURABILITY;

//					player.inventory[1] = Items.UTILITY_KEY | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[2] = Items.WORK_KEY | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[3] = Items.STAFF_KEY | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[4] = Items.ENTRANCE_KEY | Items.ITEM_DEFAULT_DURABILITY;
//					player.inventory[5] = Items.CELL_KEY | Items.ITEM_DEFAULT_DURABILITY;
				}
				if (key == '0' && mapLoaded) {
					debugFreecam = !debugFreecam;
				}
			}
		} catch (Exception ignored) {}
	}

//	public void keyRepeated(int key) {
//		super.keyRepeated(key);
//	}

	public void keyReleased(int key) {
		super.keyReleased(key);
		if (altControls) {
			try {
				int game = getGameAction(key);
				switch (game) {
				case UP:
					keyStates &= ~UP_PRESSED;
					break;
				case DOWN:
					keyStates &= ~DOWN_PRESSED;
					break;
				case LEFT:
					keyStates &= ~LEFT_PRESSED;
					break;
				case RIGHT:
					keyStates &= ~RIGHT_PRESSED;
					break;
				case FIRE:
					keyStates &= ~FIRE_PRESSED;
					break;
				}
			} catch (Exception ignored) {}
		} else {
			key = mapKey(key);
			switch (key) {
			case -1:
			case 'W':
				keyStates &= ~UP_PRESSED;
				break;
			case -2:
			case 'S':
				keyStates &= ~DOWN_PRESSED;
				break;
			case -3:
			case 'A':
				keyStates &= ~LEFT_PRESSED;
				break;
			case -4:
			case 'D':
				keyStates &= ~RIGHT_PRESSED;
				break;
			case -5:
				keyStates &= ~FIRE_PRESSED;
				break;
			}
		}
	}

	private static int mapKey(int key) {
		if (seP1 && (key == 'Q' || key == 'q' || key == 'W' || key == 'w' || key == 'Й' || key == 'й' || key == 'Ц' || key == 'ц')) {
			return -6;
		}
 		if (key == 'O' || key == 'o' || key == 'Щ' || key == 'щ') {
			return seP1 ? -7 : -6;
		}
		if (key == 'P' || key == 'p' || key == 'З' || key == 'з' || key == -8) {
			return -7;
		}
		if (key >= 'a' && key <= 'z') {
			return key - 'a' + 'A';
		}
		return key;
	}

	public void pointerPressed(int x, int y) {

	}

	public void pointerDragged(int x, int y) {

	}

	public void pointerReleased(int x, int y) {

	}

	public void sizeChanged(int w, int h) {
		canvasWidth = 0;
		canvasHeight = 0;
	}

	public void run() {
		try {
			supportsAlpha = TE.midlet.display.numAlphaLevels() > 2;
			try {
				Class.forName("com.pspkvm.system.Power");
				altControls = true;
			} catch (Throwable e) {
				String p = System.getProperty("microedition.platform");
				if (p == null) p = "null";
				nokiaE6 = p.startsWith("NokiaE6-") || p.startsWith("NokiaE7-");
				seP1 = p.startsWith("SonyEricssonP1") || p.startsWith("SonyEricssonM600");
				dontUseRgbFont = System.getProperty("com.sonyericsson.java.platform") != null // JP-7+
						|| !p.toLowerCase().startsWith("sony");
				boolean j2meloader = false;
				try {
					//noinspection ConstantValue
					j2meloader = Class.forName("javax.microedition.shell.MicroActivity") != null;
				} catch (Exception ignored) {}
				altControls = hasPointerEvents() && !"None".equals(System.getProperty("com.nokia.keyboard.type"))
						&& !nokiaE6 && !j2meloader;
			}
			if (!"true".equals(System.getProperty("supports.mixing"))
					|| (PREFETCH_SFX && !Sound.sfxPrefetched)) {
				Sound.volumeSfx = 0;
			}
			bgImg = Image.createImage("/logo.png");
			Thread.sleep(100);

			if (BUFFER_SCREEN) drawGame();
			drawScreen();

			loadFonts();
			loadTextures();

			if (objectsTexture == null) {
				noTextures = true;
				if (BUFFER_SCREEN) drawGame();
				drawScreen();
				return;
			}

			// read settings
			try {
				DataInputStream d;
				{
					RecordStore r = RecordStore.openRecordStore(SETTINGS_RECORD_NAME, false);
					byte[] data = r.getRecord(1);
					r.closeRecordStore();
					d = new DataInputStream(new ByteArrayInputStream(data));
				}
				int i;
				boolean b;

				if (d.readInt() == CONFIG_VERSION) {
					Sound.volumeMusic = d.readInt();
					i = d.readInt();
					if (!NO_SFX) Sound.volumeSfx = i;
					b = d.readBoolean();
					if (USE_M3G || USE_MASCOT_CAPSULE) use3D = b;
					b = d.readBoolean();
					if (DRAW_SHADOWS) enableShadows = b;
					b = d.readBoolean();
					altControls = b;
				}
			} catch (Exception ignored) {}

			Sound.load();
			Thread.sleep(100);

			if (System.getProperty("nomusic") != null) {
				Sound.volumeMusic = 0;
			}
			if (System.getProperty("nosfx") != null) {
				Sound.volumeSfx = 0;
			}

			Sound.playMusic(MUSIC_THEME);

			try {
				RecordStore.openRecordStore(GAME_RECORD_NAME, false).closeRecordStore();
				hasSave = true;
			} catch (Exception ignored) {}

			state = STATE_LOGO;
			paused = true;
			if (BUFFER_SCREEN) drawGame();
			drawScreen();

			long lastFrameTime = System.currentTimeMillis();
			long lastLagCounterTime = lastFrameTime;
			long lastCounterTime = lastFrameTime;
			float passedTime = 0;
			int frames = 0, ticksC = 0;
			while (true) {
				if (TE.paused || !isShown()) {
					if (!wasPaused) {
						Sound.stopMusic();
						wasPaused = true;
					}
					if (state == STATE_GAME) {
						state = STATE_PAUSED;
						selectedMenu = 0;
					}
					paused = true;
					Thread.sleep(200);
					continue;
				}
				if (wasPaused) {
					Sound.resumeMusic();
					wasPaused = false;
				}
				long now = System.currentTimeMillis();
				long passed = now - lastFrameTime;
				lastFrameTime = now;
				if (passed < 0L) passed = 0;
				if (passed > 1000L) {
					passed = 1000L;

					// huge lag, reset fps counter
					lastCounterTime = now;
					frames = 0;
				}

				Profiler.beginFrame();

				Profiler.beginFrameSection(Profiler.FRAME_TICK);

				float deltaTime = passed * TPS / 1000F;
				float animDeltaTime = deltaTime > 2 ? 2 : deltaTime;
				if (fadeIn > 0) {
					fadeIn -= ((FADE_SPEED * viewWidth) / 320f) * animDeltaTime;
					if (fadeIn <= 0) {
						fadeIn = 0;
						if (state == STATE_GAME) {
							paused = false;
						}
					}
				} else if (fadeOut > 0) {
					paused = true;
					fadeOut -= ((FADE_SPEED * viewWidth) / 320f) * animDeltaTime;
					if (fadeOut <= 0) {
						fadeOut = 0;
						if (exiting) {
							TE.midlet.notifyDestroyed();
							return;
						} else {
							Sound.playMusic(MUSIC_ESCAPED);
							state = STATE_ESCAPED;
						}
					}
				} else if (mapLoaded) {
					if (!paused) {
						if (ingameFadeIn > 0) {
							ingameFadeIn -= ((FADE_SPEED * viewWidth) / 320f) * animDeltaTime;
							if (ingameFadeIn <= 0) {
								ingameFadeIn = 0;
								player.animationTimer = 0;
							}
						} else if (ingameFadeOut > 0) {
							ingameFadeOut -= ((FADE_SPEED * viewWidth) / 320f) * animDeltaTime;
							if (ingameFadeOut <= 0) {
								ingameFadeOut = 0;
								ingameFadeIn = viewWidth >> 1;
								if (save) {
									save = false;
									newGame = false;

									if (time >= 8 * 60) day++;
									time = 7*60 + 50;

									save();

									heat = 0;
									initMap();
								} else {
									player.respawnPlayer();
								}
							}
						}
					}
					passedTime += deltaTime;
					int ticks = (int) passedTime;
					passedTime -= (float) ticks;

					if (ticks > 10) ticks = 10;
					for (int i = 0; i < ticks; ++i) {
						// tick
						if (!paused && !pausedOverlay) {
							if ((globalCounter % ANIMATION_TICKS) == 0 && ++animationFrame > 1)
								animationFrame = 0;
							tickMap();
						}

						if (debugFreecam) {
							int actions = keyStates;
							float speed = 6;
							if ((actions & GameCanvas.UP_PRESSED) != 0) {
								y -= speed;
							}
							if ((actions & GameCanvas.DOWN_PRESSED) != 0) {
								y += speed;
							}
							if ((actions & GameCanvas.LEFT_PRESSED) != 0) {
								x -= speed;
							}
							if ((actions & GameCanvas.RIGHT_PRESSED) != 0) {
								x += speed;
							}
							x = Math.min(Math.max(x, 0), width * TILE_SIZE - viewWidth);
							y = Math.min(Math.max(y, 0), height * TILE_SIZE - viewHeight);
						} else if (resetCamera) {
							if (USE_M3G || USE_MASCOT_CAPSULE) update3DSize = true;
							resetCamera = false;
							x = Math.min(Math.max(player.x - (viewWidth >> 1) + (TILE_SIZE >> 1), 0), width * TILE_SIZE - viewWidth);
							y = Math.min(Math.max(player.y - (viewHeight >> 1) + (TILE_SIZE >> 1), 0), height * TILE_SIZE - viewHeight);
						} else if (!paused && !pausedOverlay) {
							x = Math.min(Math.max(x + ((player.x - (viewWidth >> 1) + (TILE_SIZE >> 1)) - x) * CAMERA_SPEED, 0), width * TILE_SIZE - viewWidth);
							y = Math.min(Math.max(y + ((player.y - (viewHeight >> 1) + (TILE_SIZE >> 1)) - y) * CAMERA_SPEED, 0), height * TILE_SIZE - viewHeight);
						}
						ticksC++;
						globalCounter++;
					}
				}

				if (state == STATE_LOADING && mapError == 0) {
					// start game
					if (BUFFER_SCREEN) drawGame();
					drawScreen();

					Sound.stopMusic();
					Sound.playEffect(Sound.SFX_RUMBLE);

					try {
						mapLoaded = false;
						if (loadMap()) {
							mapLoaded = true;

							NPC player = this.player;
							x = Math.min(Math.max(player.x - (viewWidth >> 1) + (TILE_SIZE / 2), 0), width * TILE_SIZE - viewWidth);
							y = Math.min(Math.max(player.y - (viewHeight >> 1) + (TILE_SIZE / 2), 0), height * TILE_SIZE - viewHeight);

							bgImg = null;

							Sound.playMusic(Sound.MUSIC_LIGHTSOUT);
							Thread.sleep(1000);
							paused = true;
							state = STATE_GAME;
							fadeIn = viewWidth >> 1;
						}
					} catch (RecordStoreException e) {
						mapError = 2;
						e.printStackTrace();
					} catch (Exception e) {
						e.printStackTrace();
					}
					if (mapError == 0) mapError = 1;
				} else if (state == STATE_LOGO) {
					if (BUFFER_SCREEN) drawGame();
					drawScreen();

					Sound.playEffect(Sound.SFX_RUMBLE);
					bgImg = Image.createImage("/title.png");
					fadeIn = viewWidth >> 1;
					state = STATE_MENU;
				} else {
					if (BUFFER_SCREEN) drawGame();
					drawScreen();
				}

				// count FPS
				++frames;
				if (now >= lastCounterTime + 1000L) {
					fps = frames;
					tps = ticksC;
					lastCounterTime += 1000L;
					frames = 0;
					ticksC = 0;
				}
				if (now >= lastLagCounterTime + 5000L) {
					lastLagCounterTime += 5000L;
					npcLag = 0;
				}

				Profiler.endFrame();

				// limit FPS
				long delay = (1000L / FPS_LIMIT) - (System.currentTimeMillis() - now);
				if (delay > 0) {
					//noinspection BusyWait
					Thread.sleep(delay);
				} else Thread.yield();
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	static void writeConfig() {
		try {
			RecordStore.deleteRecordStore(SETTINGS_RECORD_NAME);
		} catch (Exception ignored) {}


		try {
			ByteArrayOutputStream baos = new ByteArrayOutputStream();
			DataOutputStream d = new DataOutputStream(baos);
			d.writeInt(CONFIG_VERSION);
			d.writeInt(Sound.volumeMusic);
			d.writeInt(NO_SFX ? 0 : Sound.volumeSfx);
			d.writeBoolean((USE_M3G || USE_MASCOT_CAPSULE) && use3D);
			d.writeBoolean(DRAW_SHADOWS && enableShadows);
			d.writeBoolean(altControls);

			byte[] b = baos.toByteArray();
			RecordStore r = RecordStore.openRecordStore(SETTINGS_RECORD_NAME, true);
			r.addRecord(b, 0, b.length);
			r.closeRecordStore();
		} catch (Exception ignored) {}
	}

	// endregion Canvas

	// region Map

	String file = "/shanktonstatepen";

	NPC player;
	NPC[] chars, renderChars;
	int width, height;

	byte[][] tiles;
	byte[][] solid;
	short[][] chipped; // {count, [progress, pos] ..} for each layer

	byte[] routineSet;

	int time = 7*60 + 50, day; // day count starts from 0
	int routine = SC_LIGHTSOUT, prevRoutine = SC_LIGHTSOUT;
	int tickCounter;

	boolean cellsClosed = true;
	boolean entranceOpen = false;
	boolean lockdown;
	boolean willLockdown;
	boolean playerWasOnRollcall;
	boolean playerWasOnMeal;
	boolean playerWasOnExcercise;
	boolean playerWasOnShowers;
	int lockdownTimer;
	boolean rollcallFace; // true if guards are above inmates
	boolean hasSnipers;
	boolean checkpointOpen;
	boolean bedDummyPlaced;

	int guardsDown;
	int inmatesDown;
	int guards;
	int inmates;
	int npcNum;

	int[] jobs; // 0 is count
	int npcSpawnX, npcSpawnY;

	byte map;
	int mapVersion;
	byte npcLevel;
	byte fightFreq;
	byte mapType;

	TiledLayer[] tiledLayer;

	boolean newGame;
	boolean save;

	NPC shakedown1;
	NPC shakedown2;

	boolean loadMap() throws Exception {
		time = 7*60 + 50;
		day = 0;
		routine = SC_LIGHTSOUT;
		prevRoutine = SC_LIGHTSOUT;
		cellsClosed = true;
		entranceOpen = false;
		tickCounter = 0;
		lockdown = false;
		willLockdown = false;
		lockdownTimer = 0;
		hasSnipers = false;
		checkpointOpen = false;
		bedDummyPlaced = false;
		guardsDown = 0;
		inmatesDown = 0;

		player = new NPC(this);
		player.name = "Player";
		player.ai = false;
		player.load(Textures.INMATE4, Textures.OUTFIT_INMATE);
		inZones = new boolean[COUNT_ZONES + 1];
		inZones[ZONE_PLAYER_CELL] = true;
		npcNum = 1;

		String tilesetFile;
		String groundFile;

		DataInputStream saveData = null;
		if (!newGame) {
			{
				RecordStore r = RecordStore.openRecordStore(GAME_RECORD_NAME, false);
				byte[] data = r.getRecord(1);
				r.closeRecordStore();
				saveData = new DataInputStream(new ByteArrayInputStream(data));
			}

			if (saveData.readInt() != SAVE_VERSION) {
				mapError = 3;
				return false;
			}
			file = saveData.readUTF();
		}

		{
			InputStream stream = null;
			if (file.charAt(0) == '/') {
				stream = getClass().getResourceAsStream(file);
//			} else if (file.indexOf(':') != -1) {
//				stream = Connector.openDataInputStream(file);
			}
			if (stream == null) throw new Exception();
			DataInputStream in = new DataInputStream(stream);
			try {
				mapVersion = in.readInt();

				map = in.readByte();

				tilesetFile = in.readUTF();
				groundFile = in.readUTF();

				npcLevel = in.readByte();
				fightFreq = in.readByte();
				mapType = in.readByte();

				int width = this.width = in.readByte() & 0xFF;
				int height = this.height = in.readByte() & 0xFF;

				tiles = new byte[4][width * height];
				objects = new short[4][];
				droppedItems = new int[4][1 + (128 << 1)];
				chipped = new short[4][1 + (128 << 1)];
				solid = new byte[4][width * height];

				routineSet = new byte[24];

				inmates = in.readByte() & 0xFF;
				guards = in.readByte() & 0xFF;

				npcSpawnX = in.readByte() & 0xFF;
				npcSpawnY = in.readByte() & 0xFF;

				// jobs
				jobs = new int[COUNT_JOBS];
				player.job = in.readByte();
				jobs[0] = in.readByte();
				for (int i = 1; i < COUNT_JOBS; ++i) {
					if (in.readByte() != 0) {
						jobs[i] = JOB_EXISTING_BIT | JOB_UNOCCUPIED;
					}
				}

				// zones
				{
					int[] zones = this.zones = new int[COUNT_ZONES << 2];
					for (int i = 0; i < COUNT_ZONES; ++i) {
						zones[i << 2] = in.readShort();
						zones[(i << 2) + 1] = in.readShort();
						zones[(i << 2) + 2] = in.readShort();
						zones[(i << 2) + 3] = in.readShort();
					}
				}

				// tiles
				{
					for (int layer = 0; layer < 4; ++layer) {
						int n = in.readShort();
						byte[] tiles = this.tiles[layer];
						for (int i = 0; i < n; ++i) {
							tiles[i] = in.readByte();
						}
					}
				}

				// objects
				for (int layer = 0; layer < 4; ++layer) {
					short numObjects = in.readShort();
					short[] objects = this.objects[layer] = new short[1 + ((numObjects + 4) << 2)];
					objects[0] = numObjects;
					for (int i = 0; i < numObjects; ++i) {
						objects[(i << 2) + 1] = (short) (in.readByte() & 0xFF);
						objects[(i << 2) + 2] = in.readShort();
						objects[(i << 2) + 3] = (short) (in.readByte() & 0xFF);
						objects[(i << 2) + 4] = (short) (in.readByte() & 0xFF);
					}
				}

				// lights
				this.lights = readPositions(in);

				// topObjects
				{
					short numObjects = in.readShort();
					short[] topObjects = this.topObjects = new short[1 + (numObjects << 1)];
					topObjects[0] = numObjects;
					for (int i = 0; i < numObjects; ++i) {
						short idx = in.readShort();
						topObjects[(i << 1) + 1] = idx;
						topObjects[(i << 1) + 2] = (short) (objects[LAYER_GROUND][idx + 1] == Objects.SECURITY_CAMERA ? TPS : 0);
					}
				}

				// waypoints

				this.roamPositions = readPositions(in);
				this.rollcallPositions = readPositions(in);
				this.canteenServingPositions = readPositions(in);
				this.showerPositions = readPositions(in);

				this.guardRoamPositions = readPositions(in);
				this.guardRollcallPositions = readPositions(in);
				this.guardCanteenPositions = readPositions(in);
				this.guardGymPositions = readPositions(in);
				this.guardShowerPositions = readPositions(in);

				this.guardBeds = readPositions(in);

				canteenSeatsPositions = new short[1 + ((inmates + 20) << 1)];

				{
					short num = in.readShort();
					short[] gymPositions = this.gymPositions = new short[1 + (num * 3)];
					gymPositions[0] = num;
					for (int i = 0; i < num; ++i) {
						in.readByte(); // object id is not used yet
						int x = in.readByte() & 0xFF;
						int y = in.readByte() & 0xFF;
						gymPositions[(i << 1) + 1] = (short) (x | (y << 8));
						gymPositions[(i << 1) + 2] = -1;
					}
				}

				// npc
				{
					chars = new NPC[inmates + guards + 16];
					renderChars = new NPC[chars.length];

					int addedInmates = 0;
					int addedGuards = 0;

					short num = in.readShort();
					for (int i = 0; i < num; ++i) {
						int obj = in.readByte() & 0xFF;
						int x = in.readByte() & 0xFF;
						int y = in.readByte() & 0xFF;

						switch (obj) {
						case Objects.PLAYER_BED: {
							chars[0] = player;
							player.x = (player.bedX = x) * TILE_SIZE;
							player.y = (player.bedY = y) * TILE_SIZE + 2;
							player.animation = NPC.ANIM_LYING;
							break;
						}
						case Objects.BED: {
							if (addedInmates < inmates - 1) {
								NPC npc = chars[npcNum] = new NPC(this);
								npc.id = npcNum++;
								npc.typedId = addedInmates++;
								npc.name = pickName();
								npc.x = (npc.bedX = x) * TILE_SIZE;
								npc.y = (npc.bedY = (y - 1)) * TILE_SIZE + 2;
								npc.animation = NPC.ANIM_LYING;
								npc.load(NPC.rng.nextInt(Textures.INMATE4 + 1), Textures.OUTFIT_INMATE);
							}
							break;
						}
						case Objects.AI_WP_GUARD_GENERAL: {
							if (addedGuards < guards) {
								NPC npc = chars[npcNum] = new NPC(this);
								npc.id = npcNum++;
								npc.typedId = addedGuards++;
								npc.name = pickName();
								npc.outfitItem = Items.GUARD_OUTFIT | Items.ITEM_DEFAULT_DURABILITY;
								npc.weapon = Items.BATON | Items.ITEM_DEFAULT_DURABILITY;
								npc.x = x * TILE_SIZE;
								npc.y = y * TILE_SIZE;
								npc.load(Textures.GUARD, Textures.OUTFIT_GUARD);
							}
							break;
						}
						case Objects.AI_WP_DOCTOR_WORK: {
							NPC npc = chars[npcNum] = new NPC(this);
							npc.id = npcNum++;
							npc.bedX = x;
							npc.bedY = y;
							npc.x = npcSpawnX * TILE_SIZE;
							npc.y = npcSpawnY * TILE_SIZE;
							npc.targetReached = true;
							npc.load(Textures.DOCTOR, -1);
							break;
						}
						case Objects.AI_WP_EMPLOYMENT_OFFICER: {
							NPC npc = chars[npcNum] = new NPC(this);
							npc.id = npcNum++;
							npc.bedX = x;
							npc.bedY = y;
							npc.x = npcSpawnX * TILE_SIZE;
							npc.y = npcSpawnY * TILE_SIZE;
							npc.targetReached = true;
							npc.load(Textures.EMPLOYMENT_OFFICER, -1);
							break;
						}
						case Objects.PRISON_SNIPER: {
							NPC npc = chars[npcNum] = new NPC(this);
							npc.id = npcNum++;
							npc.x = x * TILE_SIZE;
							npc.y = y * TILE_SIZE;
							npc.load(Textures.SNIPER, -1);
							hasSnipers = true;
							break;
						}
						case Objects.JUNGLE_CHECKPOINT_GUARD: {
							NPC npc = chars[npcNum] = new NPC(this);
							npc.id = npcNum++;
							npc.x = x * TILE_SIZE;
							npc.y = y * TILE_SIZE;
							npc.load(Textures.CHECKPOINT_GUARD, -1);
							break;
						}
						}
					}
				}

				// containers
				{
					short num = in.readShort();
					int[] containers = this.containers = new int[1 + num * (3 + 20)];
					containers[0] = num;

					int idx = 1;
					for (int i = 0; i < num; ++i) {
						containers[idx++] = in.readShort() << 2;
						int obj = in.readByte() & 0xFF;
						if (obj == Objects.PLAYER_DESK) {
							player.desk = idx - 1;
							obj = 0;
						} else {
							obj = -obj;
						}
						containers[idx++] = obj;
						idx += (containers[idx] = in.readByte() & 0xFF) + 1;
					}
				}

				// items
				{
					short num = in.readShort();

					for (int i = 0; i < num; ++i) {
						int item = in.readInt();
						int layer = in.readByte();
						int x = in.readByte();
						int y = in.readByte();

						if (newGame) addItem(x, y, item, layer);
					}
				}

				// schedule
				{
					for (int i = 0; i < 24; ++i) {
						routineSet[i] = in.readByte();
					}
				}

				if ((in.readShort() & 0xFFFF) != 0xFFEF) {
					throw new Exception();
				}

				boolean gardening = false;
				if ((jobs[JOB_JANITOR] & JOB_EXISTING_BIT) != 0
						|| (gardening = (jobs[JOB_GARDENING] & JOB_EXISTING_BIT) != 0)) {
					dirt = new short[6];
					dirt[2] = (short) (objects[LAYER_GROUND][0] << 2);
					addObject(gardening ? Objects.OUTSIDE_DIRT : Objects.FLOOR_DIRT, gardening ? 43 : 47, 1, 1, 0, 0, LAYER_GROUND);
					dirt[5] = (short) (objects[LAYER_GROUND][0] << 2);
					addObject(gardening ? Objects.OUTSIDE_DIRT : Objects.FLOOR_DIRT, gardening ? 43 : 47, 1, 1, 0, 0, LAYER_GROUND);
				}

			} finally {
				in.close();
			}
		}

		rollcallFace = guardRollcallPositions[2] < rollcallPositions[2];

		allocatePathfind();

		if (saveData != null) {
			try {
				if (saveData.readByte() != map) {
					mapError = 3;
					return false;
				}
				if (saveData.readInt() != mapVersion) {
					mapError = 3;
					return false;
				}

				day = saveData.readInt();
				money = saveData.readInt();
				for (int i = 1; i < COUNT_JOBS; ++i) {
					jobs[i] = saveData.readInt();
				}

				checkpointOpen = saveData.readBoolean();
				if (checkpointOpen) openCheckpoint();

				bedDummyPlaced = saveData.readBoolean();

				int[] containers = this.containers;
				short[] groundObjects = this.objects[LAYER_GROUND];
				int idx = 1;
				for (int i = 0; i < containers[0]; ++i) {
					int objIdx = containers[idx++];
					containers[idx++] = saveData.readInt();
					int count = containers[idx++];
					for (int j = 0; j < count; ++j) {
						int k = saveData.readInt();
						// apparently items in toilets should not be saved
						containers[idx++] = count == 3 ? Items.ITEM_NULL : k;
					}
					// container position
					groundObjects[objIdx + 3] = saveData.readByte();
					groundObjects[objIdx + 4] = saveData.readByte();
				}

				int i;
				while ((i = saveData.readShort()) != -1) {
					chars[i].load(saveData);
				}

				for (int l = 0; l < 4; ++l) {
					int[] items = this.droppedItems[l];
					int n = saveData.readInt();
					if (n > (items.length - 1) >> 1) {
						this.droppedItems[l] = items = new int[(n << 1) + 1];
					}
					items[0] = n;
					for (i = 0; i < n; ++i) {
						items[(i << 1) + 1] = saveData.readInt();
						items[(i << 1) + 2] = saveData.readInt();
					}

					short[] chipped = this.chipped[l];
					n = saveData.readShort();
					if (n > (chipped.length - 1) >> 1) {
						this.chipped[l] = chipped = new short[(n << 1) + 1];
					}
					chipped[0] = (short) n;
					for (i = 0; i < n; ++i) {
						chipped[(i << 1) + 1] = saveData.readShort();
						chipped[(i << 1) + 2] = saveData.readShort();
					}

					short[] objects = this.objects[l];
					while ((i = saveData.readShort()) != -1) {
						i = i << 2;
						objects[i + 1] = saveData.readShort();
						objects[i + 2] = saveData.readShort();
						objects[i + 3] = saveData.readByte();
						objects[i + 4] = saveData.readByte();
					}
				}
			} catch (Exception e) {
				e.printStackTrace();
				mapError = 2;
				return false;
			}
		}

		// load map textures
		{
			tilesTexture = loadTiles(tilesetFile);
			groundTexture = loadTiles(groundFile);
		}

		if (USE_TILED_LAYER) {
			tiledLayer = new TiledLayer[4];
			for (int i = 0; i < 4; ++i) {
				tiledLayer[i] = new TiledLayer(width, height, tilesTexture, TILE_SIZE, TILE_SIZE);
			}
		}
		
		// load map-specific items
		DESK1[0] = DESK1_BASE_COUNT;
		DESK2[0] = DESK2_BASE_COUNT;
		NPC_CARRY[0] = NPC_CARRY_BASE_COUNT;
		
		switch (map) {
		case MAP_PERKS:
			DESK1[0] = DESK1_BASE_COUNT + 11;
			NPC_CARRY[0] = NPC_CARRY_BASE_COUNT + 12;

			DESK1[DESK1_BASE_COUNT + 1] = Items.SPONGE;
			DESK1[DESK1_BASE_COUNT + 2] = Items.DVD;
			DESK1[DESK1_BASE_COUNT + 3] = Items.COOKIE;
			DESK1[DESK1_BASE_COUNT + 4] = Items.MUFFIN;
			DESK1[DESK1_BASE_COUNT + 5] = Items.SILK_HANDKERCHIEF;
			DESK1[DESK1_BASE_COUNT + 6] = Items.DELUXE_TOILET_ROLL;
			DESK1[DESK1_BASE_COUNT + 7] = Items.TEDDY_BEAR;
			DESK1[DESK1_BASE_COUNT + 8] = Items.HAND_CREAM;
			DESK1[DESK1_BASE_COUNT + 9] = Items.POSTCARD;
			DESK1[DESK1_BASE_COUNT + 10] = Items.PEDICURE_KIT;
			DESK1[DESK1_BASE_COUNT + 11] = Items.HAND_FAN;

			NPC_CARRY[NPC_CARRY_BASE_COUNT + 1] = Items.TV_REMOTE;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 2] = Items.SPONGE;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 3] = Items.DVD;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 4] = Items.COOKIE;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 5] = Items.MUFFIN;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 6] = Items.SILK_HANDKERCHIEF;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 7] = Items.DELUXE_TOILET_ROLL;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 8] = Items.TEDDY_BEAR;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 9] = Items.HAND_CREAM;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 10] = Items.POSTCARD;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 11] = Items.PEDICURE_KIT;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 12] = Items.HAND_FAN;
			break;
		case MAP_STALAGFLUCHT:
			DESK1[0] = DESK1_BASE_COUNT + 4;
			NPC_CARRY[0] = NPC_CARRY_BASE_COUNT + 4;

			DESK1[DESK1_BASE_COUNT + 1] = Items.POCKET_WATCH;
			DESK1[DESK1_BASE_COUNT + 2] = Items.FAMILY_PHOTO;
			DESK1[DESK1_BASE_COUNT + 3] = Items.SERVICE_MEDAL;
			DESK1[DESK1_BASE_COUNT + 4] = Items.DOG_TAG;
			
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 1] = Items.POCKET_WATCH;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 2] = Items.FAMILY_PHOTO;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 3] = Items.SERVICE_MEDAL;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 4] = Items.DOG_TAG;
			break;
		case MAP_JUNGLE:
			DESK1[0] = DESK1_BASE_COUNT + 6;
			DESK2[0] = DESK2_BASE_COUNT + 1;
			NPC_CARRY[0] = NPC_CARRY_BASE_COUNT + 7;

			DESK1[DESK1_BASE_COUNT + 1] = Items.BANANAS;
			DESK1[DESK1_BASE_COUNT + 2] = Items.GREEN_HERB;
			DESK1[DESK1_BASE_COUNT + 3] = Items.VINES;
			DESK1[DESK1_BASE_COUNT + 4] = Items.COCONUT;
			DESK1[DESK1_BASE_COUNT + 5] = Items.MANGO;
			DESK1[DESK1_BASE_COUNT + 6] = Items.TRIBAL_DRUM;

			DESK2[DESK2_BASE_COUNT] = Items.RED_HERB;
			
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 1] = Items.BANANAS;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 2] = Items.GREEN_HERB;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 3] = Items.RED_HERB;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 4] = Items.VINES;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 5] = Items.COCONUT;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 6] = Items.MANGO;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 7] = Items.TRIBAL_DRUM;
			break;
		case MAP_SANPANCHO:
			DESK1[0] = DESK1_BASE_COUNT + 5;
			NPC_CARRY[0] = NPC_CARRY_BASE_COUNT + 5;

			DESK1[DESK1_BASE_COUNT + 1] = Items.RED_CHILI;
			DESK1[DESK1_BASE_COUNT + 2] = Items.SAND;
			DESK1[DESK1_BASE_COUNT + 3] = Items.SOMBRERO;
			DESK1[DESK1_BASE_COUNT + 4] = Items.PONCHO;
			DESK1[DESK1_BASE_COUNT + 5] = Items.BURRITO;

			NPC_CARRY[NPC_CARRY_BASE_COUNT + 1] = Items.RED_CHILI;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 2] = Items.SAND;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 3] = Items.SOMBRERO;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 4] = Items.PONCHO;
			NPC_CARRY[NPC_CARRY_BASE_COUNT + 5] = Items.BURRITO;
			break;
		default:
			break;
		}

		initMap();
		System.gc();
		return true;
	}

	private static short[] readPositions(DataInputStream in) throws Exception {
		short num = in.readShort();
		short[] res = new short[1 + (num << 1)];
		res[0] = num;
		for (int i = 0; i < num; ++i) {
			res[(i << 1) + 1] = (short) (in.readByte() & 0xFF);
			res[(i << 1) + 2] = (short) (in.readByte() & 0XFF);
		}
		return res;
	}

	void save() {
		try {
			RecordStore.deleteRecordStore(GAME_RECORD_NAME);
		} catch (Exception ignored) {}

		try {
			ByteArrayOutputStream baos = new ByteArrayOutputStream();
			DataOutputStream d = new DataOutputStream(baos);

			d.writeInt(SAVE_VERSION);
			d.writeUTF(file);
			d.writeByte(map);
			d.writeInt(mapVersion);

			d.writeInt(day);
			d.writeInt(money);
			for (int i = 1; i < COUNT_JOBS; ++i) {
				d.writeInt(jobs[i]);
			}

			d.writeBoolean(checkpointOpen);
			d.writeBoolean(bedDummyPlaced);

			int[] containers = this.containers;
			short[] groundObjects = this.objects[LAYER_GROUND];
			int idx = 1;
			for (int i = 0; i < containers[0]; ++i) {
				int objIdx = containers[idx++];
				d.writeInt(containers[idx++]);
				int count = containers[idx++];
				for (int j = 0; j < count; ++j) {
					d.writeInt(containers[idx++]);
				}
				// container position
				d.writeByte(groundObjects[objIdx + 3]);
				d.writeByte(groundObjects[objIdx + 4]);
			}

			for (int i = 0; i < npcNum; ++i) {
				chars[i].save(d);
			}
			d.writeShort(-1);

			for (int l = 0; l < 4; ++l) {
				int[] items = droppedItems[l];
				int n = items[0];
				d.writeInt(n);
				for (int i = 0; i < n; ++i) {
					d.writeInt(items[(i << 1) + 1]);
					d.writeInt(items[(i << 1) + 2]);
				}

				short[] chipped = this.chipped[l];
				n = chipped[0];
				d.writeShort(n);
				for (int i = 0; i < n; ++i) {
					d.writeShort(chipped[(i << 1) + 1]);
					d.writeShort(chipped[(i << 1) + 2]);
				}

				short[] objects = this.objects[l];
				n = objects[0];
				for (int i = 0; i < n; ++i) {
					int obj = objects[(i << 2) + 1];
					if (obj >= 0) continue;
					d.writeShort(i);
					d.writeShort(obj);
					d.writeShort(objects[(i << 2) + 2]);
					d.writeByte(objects[(i << 2) + 3]);
					d.writeByte(objects[(i << 2) + 4]);
				}
				d.writeShort(-1);
			}

			byte[] b = baos.toByteArray();
			RecordStore r = RecordStore.openRecordStore(GAME_RECORD_NAME, true);
			r.addRecord(b, 0, b.length);
			r.closeRecordStore();
			hasSave = true;
		} catch (Exception e) {
			e.printStackTrace();
			saveProblem = true;
		}
	}

	void initMap() {
		int width = this.width;
		int height = this.height;

		boolean initSeats = canteenSeatsPositions[0] == 0;
		for (int l = 0; l < 4; ++l) {
			byte[] tiles = this.tiles[l];
			byte[] solid = this.solid[l];

			if (USE_TILED_LAYER) {
				// fill tiled layer
				for (int y = 0; y < height; ++y) {
					for (int x = 0; x < width; ++x) {
						byte t = tiles[x + y * width];
						tiledLayer[l].setCell(x, y, t == 100 || t == 96 || t == 92 ? 0 : t < 0 ? 13 : t);
					}
				}
			}

			// fill collision lookup
			for (int i = 0; i < width * height; ++i) {
				byte t = tiles[i];
				solid[i] = l == LAYER_UNDERGROUND ? (t == 100 ? COLL_NONE : COLL_SOLID) : getTileCollision(t);
			}

			{
				short[] chipped = this.chipped[l];
				int n = chipped[0];
				for (int i = 0; i < n; ++i) {
					int p = chipped[(i << 1) + 1];
					if (p == 0) {
						continue;
					}

					int pos = chipped[(i << 1) + 2];
					int x = (pos & 0xFF);
					int y = ((pos >> 8) & 0xFF);
					pos = y * width + x;
					p = p & 0xFF;

					if (p >= 100) {
						byte t = tiles[pos];
						byte m = t < 0 ? (byte) -t : t;
						if (l == LAYER_VENT) {
							int obj = getObjectIdxAt(x, y, l);
							if (objects[l][obj + 1] == Objects.VENT_SLATS) {
								solid[pos] = COLL_NONE;
								objects[l][obj + 2] |= 1 << 12;
							} else {
								objects[l][obj + 2] = p == 101 ? (short) (82 | (1 << 8) | (1 << 10)) : (81 | (1 << 8) | (1 << 10));
							}
						} else if (l == LAYER_UNDERGROUND) {
							tiles[pos] = 100;
							solid[pos] = p >= 120 ? COLL_SOLID : COLL_NONE;
						} else if (getTileCollision(m) != COLL_NONE) {
							tiles[pos] = (byte) -m;
							solid[pos] = p > 100 ? COLL_POSTER : COLL_DIGGED_WALL;
							if (USE_TILED_LAYER) {
								tiledLayer[l].setCell(x, y, p == 102 ? m : 13);
							}
						}
					}
				}
			}

			short[] objects = this.objects[l];
			if (objects != null) {
				int n = objects[0];
				for (int i = 0; i < n; ++i) {
					int idx = i << 2;
					byte s;
					int obj = objects[idx + 1];
					if ((s = getObjectCollision(obj)) == COLL_NONE) {
						continue;
					}

					short x = objects[idx + 3], y = objects[idx + 4];

					if (obj == Objects.STASH && day == 0) {
						if (NPC.rng.nextInt(10) != 0) {
							// delete object
							objects[idx + 1] = -Objects.STASH;
							objects[idx + 2] |= 1 << 12;
							s = COLL_NONE;
						}
					} else if (initSeats && obj == Objects.CHAIR && isInZone(x * TILE_SIZE, y * TILE_SIZE, ZONE_CANTEEN)) {
						int p = ((canteenSeatsPositions[0]++) << 1) + 1;
						canteenSeatsPositions[p] = (short) ((x & 0xFF) | ((y & 0xFF) << 8));
						canteenSeatsPositions[p + 1] = -1;
					} else if (obj == Objects.PLAYER_BED) {
						while ((objects[idx + 2] & 0xFF) > 160) objects[idx + 2]--;
					} else if (obj == Objects.BED) {
						while ((objects[idx + 2] & 0xFF) > 163) objects[idx + 2]--;
					}

					short sprite = objects[idx + 2];
					for (int y2 = y - ((sprite & (3 << 10)) >> 10); y > y2; --y) {
						for (int x2 = 0; x2 < ((sprite & (3 << 8)) >> 8); ++x2) {
							int p = x + x2 + y * width;
							if (solid[p] == COLL_SOLID && (s == COLL_SOLID_INTERACT || s == COLL_DETECTOR)) continue;
							solid[p] = s;
						}
					}
				}
			}
		}

		{
			// reset seats
			short[] positions = canteenSeatsPositions;
			int n = positions[0];
			for (int i = 1; i < n; i += 2) {
				canteenSeatsPositions[i + 1] = -1;
			}

			positions = gymPositions;
			n = positions[0];
			for (int i = 1; i < n; i += 2) {
				canteenSeatsPositions[i + 1] = -1;
			}
		}

		int n, j;

		if (day == 0) {
			// first day

			// assign jobs
			int jobsLeft = jobs[0];
			if (player.job != JOB_UNEMPLOYED) {
				jobs[player.job] = JOB_EXISTING_BIT | player.id;
				jobsLeft -= 1;
			}

			n = npcNum;
			for (int i = 1; i < n; ++i) {
				NPC npc = chars[i];
				if (npc == null || (!npc.inmate && !npc.guard)) continue;
				// reference: https://www.youtube.com/watch?v=KjABxz-7YfA
				int b = npcLevel * 25;
				npc.statStrength = Math.max(5, Math.min(90, b + NPC.rng.nextInt(25)));
				npc.statSpeed = Math.max(5, Math.min(90, b + NPC.rng.nextInt(25)));
				npc.statIntellect = Math.max(5, Math.min(90, b + NPC.rng.nextInt(25)));
				if (npc.guard) {
					npc.statOpinion = 15 + NPC.rng.nextInt(65);
				} else if (npcLevel == 1) {
					npc.statOpinion = 50 + NPC.rng.nextInt(50);
				} else {
					// TODO
					npc.statOpinion = Math.max(5, Math.min(90, 60 - b + NPC.rng.nextInt(30)));
				}
				npc.health = npc.statStrength >> 1;

				npc.updateItems();

				if (npc.inmate) {
					if (jobsLeft > 0) {
						for (int k = 1; k < COUNT_JOBS; ++k) {
							if ((jobs[k] & JOB_EXISTING_BIT) == 0 || (jobs[k] & JOB_OWNER_MASK) != JOB_UNOCCUPIED)
								continue;
							npc.job = k;
							jobs[k] = JOB_EXISTING_BIT | npc.id;
							jobsLeft--;
							break;
						}
					}
				}
			}

			// init containers
			int[] containers = this.containers;
			if (containers == null) return;
			n = containers[0];
			int idx = 1;
			for (int i = 0; i < n; ++i) {
				int objIdx = containers[idx++];
				int owner = containers[idx++];
				if (owner == -Objects.TOILET) {
					containers[idx + 1] = Items.ITEM_NULL;
					containers[idx + 2] = Items.ITEM_NULL;
					containers[idx + 3] = Items.ITEM_NULL;
				} else if (owner == -Objects.JOB_GARDENING_TOOLS) {
					for (j = 0; j < 20; ++j) {
						containers[idx + 1 + j] = Items.HOE | Items.ITEM_DEFAULT_DURABILITY;
					}
				} else if (owner == -Objects.JOB_CLEANING_SUPPLIES) {
					for (j = 0; j < 20; ++j) {
						int item;
						switch (NPC.rng.nextInt(6)) {
						case 0:
						case 1:
							item = Items.MOP | Items.ITEM_DEFAULT_DURABILITY;
							break;
						case 2:
						case 3:
							item = Items.BROOM | Items.ITEM_DEFAULT_DURABILITY;
							break;
						case 4:
							item = Items.TUB_OF_BLEACH | Items.ITEM_DEFAULT_DURABILITY;
							break;
						case 5:
							item = Items.PLUNGER | Items.ITEM_DEFAULT_DURABILITY;
							break;
						default:
							continue;
						}
						containers[idx + 1 + j] = item;
					}
				} else if (owner == -Objects.CUTLERY_TABLE) { // TODO should refill every day actually
					for (j = 0; j < 20; ++j) {
						int item;
						switch (NPC.rng.nextInt(4)) {
						case 0:
							item = Items.PLASTIC_SPOON | Items.ITEM_DEFAULT_DURABILITY;
							break;
						case 1:
							item = Items.PLASTIC_KNIFE | Items.ITEM_DEFAULT_DURABILITY;
							break;
						case 2:
							item = Items.PLASTIC_FORK | Items.ITEM_DEFAULT_DURABILITY;
							break;
						default:
							continue;
						}
						containers[idx + 1 + j] = item;
					}
				} else {
					if (owner == -Objects.DESK) {
						short[] objects = this.objects[LAYER_GROUND];
						byte[] solid = this.solid[LAYER_GROUND];

						int x = objects[objIdx + 3];
						int y = objects[objIdx + 4];
						NPC res = null;
						for (int k = 1; k < npcNum; ++k) {
							NPC npc = chars[k];
							if (npc == null || !npc.inmate) continue;
							int x0, y0;
							int x1 = x0 = x, y1 = y0 = y;
							int x2 = npc.bedX, y2 = npc.bedY;
							int dx = x - x2;
							int dy = y - y2;
							if (dx * dx + dy * dy > 4 * 4) {
								// too far
								continue;
							}

							dx = Math.abs(x2 - x0);
							dy = Math.abs(y2 - y0);

							int sx = (x0 < x2) ? 1 : -1;
							int sy = (y0 < y2) ? 1 : -1;

							int e = dx - dy;

							while (true) {
								if (x1 == x2 && y1 == y2) {
									res = npc;
									break;
								}
								if ((x1 != x0 || y1 != y0)
										&& x1 >= 0 && y1 >= 0 && x1 < width && y1 < height) {
									byte s = solid[x1 + y1 * width];
									if (s == COLL_SOLID || s == COLL_SOLID_TRANSPARENT || s == COLL_WALL_INTERACT || s == COLL_DOOR) {
										break;
									}
								}

								int e2 = e * 2;
								if (e2 > -dy) {
									e -= dy;
									x1 += sx;
								}
								if (e2 < dx) {
									e += dx;
									y1 += sy;
								}
							}
							if (res != null) {
								if (res.desk != 0) {
									dx = x - res.bedX;
									dy = y - res.bedY;

									objIdx = containers[res.desk];
									x = objects[objIdx + 3];
									y = objects[objIdx + 4];
									int dx2 = x - npc.bedX, dy2 = y - res.bedY;
									if (dx * dx + dy * dy > dx2 * dx2 + dy2 * dy2) {
										continue;
									}
								}
								containers[idx - 1] = res.id;
								res.desk = idx - 2;
								break;
							}
						}

						int numItems = NPC.rng.nextInt(6);
						for (int k = 0; k < numItems; ++k) {
							int[] items = NPC.rng.nextInt(3) == 0 ? DESK2 : DESK1;
							int item = items[1 + NPC.rng.nextInt(items[0])];
							containers[idx + 5 + k] = item | Items.ITEM_DEFAULT_DURABILITY;
						}
					}
					containers[idx + 1] = Items.COMB | Items.ITEM_DEFAULT_DURABILITY;
					containers[idx + 2] = Items.TUBE_OF_TOOTHPASTE | Items.ITEM_DEFAULT_DURABILITY;
					containers[idx + 3] = Items.ROLL_OF_TOILET_PAPER | Items.ITEM_DEFAULT_DURABILITY;
					containers[idx + 4] = Items.SOAP | Items.ITEM_DEFAULT_DURABILITY;
				}

				idx += containers[idx] + 1;
			}
		} else {
			n = npcNum;
			for (int i = 1; i < n; ++i) {
				NPC npc = chars[i];
				if (npc == null || !npc.inmate) continue;

				npc.updateItems();
				if (npc.job == 0) {
					for (int k = 1; k < COUNT_JOBS; ++k) {
						if ((jobs[k] & JOB_EXISTING_BIT) == 0 || (jobs[k] & JOB_OWNER_MASK) != JOB_UNOCCUPIED)
							continue;
						npc.job = k;
						jobs[k] = JOB_EXISTING_BIT | npc.id;
						break;
					}
				}
			}

			// refill desks
			int[] containers = this.containers;
			if (containers == null) return;
			n = containers[0];
			int idx = 1;
			for (int i = 0; i < n; ++i) {
				idx++;
				int owner = containers[idx++];
				if (owner > 0) {
					int numItems = NPC.rng.nextInt(6);
					for (int k = 0; k < numItems; ++k) {
						int[] items = NPC.rng.nextInt(3) == 0 ? DESK2 : DESK1;
						int item = items[1 + NPC.rng.nextInt(items[0])];
						containers[idx + 5 + k] = item | Items.ITEM_DEFAULT_DURABILITY;
					}
					containers[idx + 1] = Items.COMB | Items.ITEM_DEFAULT_DURABILITY;
					containers[idx + 2] = Items.TUBE_OF_TOOTHPASTE | Items.ITEM_DEFAULT_DURABILITY;
					containers[idx + 3] = Items.ROLL_OF_TOILET_PAPER | Items.ITEM_DEFAULT_DURABILITY;
					containers[idx + 4] = Items.SOAP | Items.ITEM_DEFAULT_DURABILITY;
				}

				idx += containers[idx] + 1;
			}
		}

		System.arraycopy(chars, 0, renderChars, 0, chars.length);
		updateDoors();

		if ((jobs[JOB_JANITOR] & JOB_EXISTING_BIT) != 0 || (jobs[JOB_GARDENING] & JOB_EXISTING_BIT) != 0) {
			nextDirtPos = NPC.rng.nextInt(roamPositions[0]);
			updateDirt(0);
			updateDirt(1);
		}

		int roamPos;
		short[] arr = guardRoamPositions;
		NPC.guardRoamPos = NPC.rng.nextInt(arr[0]);

		// reset npcs
		j = 0;
		n = npcNum;
		for (int i = 1; i < n; ++i) {
			NPC npc = chars[i];
			if (npc == null) continue;

			if (npc.guard) {
				if (npc.aiState == NPC.AI_SHAKEDOWN) continue;

				// TODO check
				if (npc.typedId >= 3 && j < guardBeds[0]) {
					npc.xFloat = npc.x = (npc.bedX = guardBeds[(j << 1) + 1]) * TILE_SIZE;
					npc.yFloat = npc.y = (npc.bedY = guardBeds[(j << 1) + 2]) * TILE_SIZE;
					j++;
				} else {
					if ((roamPos = NPC.guardRoamPos++) >= arr[0]) {
						roamPos = NPC.guardRoamPos = 0;
					}
					npc.correctPath = false;
					npc.xFloat = npc.x = guardRoamPositions[(roamPos << 1) + 1] * TILE_SIZE;
					npc.yFloat = npc.y = guardRoamPositions[(roamPos << 1) + 2] * TILE_SIZE;
					npc.aiState = NPC.AI_RESET;
				}
			} else if (npc.inmate) {
				npc.correctPath = false;
				npc.xFloat = npc.x = npc.bedX * TILE_SIZE;
				npc.yFloat = npc.y = npc.bedY * TILE_SIZE + 2;
				npc.aiState = NPC.AI_RESET;
				npc.selling = false;
			} else if (npc.bodyId != Textures.SNIPER && npc.bodyId != Textures.CHECKPOINT_GUARD) {
				npc.correctPath = false;
				npc.xFloat = npc.x = npcSpawnX * TILE_SIZE;
				npc.yFloat = npc.y = npcSpawnY * TILE_SIZE;
				npc.aiState = NPC.AI_RESET;
			}
		}

		pickRandomNPC(false, true).selling = true;
		pickRandomNPC(false, true).selling = true;

		time = routineSet[8] == SC_LIGHTSOUT ? 8 * 60 + 50 : (7 * 60 + 50);
		guardsDown = 0;
		inmatesDown = 0;
		fatigue = 20;
		cellsClosed = true;

		if (USE_M3G || USE_MASCOT_CAPSULE) update3DLightingColor();
	}

	void startLockdown() {
		if (lockdown || willLockdown) return;
		lockdownTimer = 99;
		heat = 100;
		willLockdown = true;
		playerSeenByGuards = false;
		Sound.stopEffect();
		Sound.stopMusic();
		Sound.playEffect(Sound.SFX_BELL);
		Sound.playMusic(MUSIC_LOCKDOWN);
	}

	void tickMap() {
		if (sendToSolitary) {
			sendToSolitary = false;
			inSolitary = true;
			action = NPC.ACT_NONE;
			progress = 0;
			time = 7*60 + 50;
			day += 3;
			lockdown = false;
			willLockdown = false;
			routine = SC_LIGHTSOUT;
			cellsClosed = true;
			entranceOpen = false;
			resetCamera = true;
			guardsDown = 0;
			inmatesDown = 0;
			checkpointOpen = false;
			bedDummyPlaced = false;
			Sound.playMusic(Constants.MUSIC_LIGHTSOUT);

			// TODO reset containers
			removeIllegalItems(player.desk);

			// reset player
			NPC player = this.player;
			int obj = findObject(Objects.SOLITARY_BED, LAYER_GROUND, 0);
			player.xFloat = player.x = objects[LAYER_GROUND][obj + 3] * TILE_SIZE;
			player.yFloat = player.y = (objects[LAYER_GROUND][obj + 4] - 1) * TILE_SIZE + 2;
			ingameFadeIn = viewWidth >> 1;
			player.animation = NPC.ANIM_LYING;
			for (int i = 0; i < 6; ++i) {
				player.inventory[i] = Items.ITEM_NULL;
			}
			selectedInventory = -1;
			player.outfitItem = Items.INMATE_OUTFIT | Items.ITEM_DEFAULT_DURABILITY;
			player.weapon = Items.ITEM_NULL;
			heat = 0;
			player.job = JOB_UNEMPLOYED;
			player.layer = LAYER_GROUND;
			player.fighting = 0;
			
			// reset map
			int size = width * height;
			for (int layer = 0; layer < 4; ++layer) {
				for (int i = 0; i < size; ++i) {
					if (layer == LAYER_UNDERGROUND) {
						tiles[layer][i] = 0;
						solid[layer][i] = COLL_SOLID;
						continue;
					}
					byte t = tiles[layer][i];
					if (t < 0) {
						tiles[layer][i] = (byte) -t;
						solid[layer][i] = COLL_SOLID;
					} else if (t == 100) {
						tiles[layer][i] = 0;
					}
				}
				int[] items = droppedItems[layer];
				items[0] = 0;
				size = (items.length - 1) >> 1;
				// TODO remove only illegal items?
				for (int i = 0; i < size; ++i) {
					items[(i << 1) + 1] = Items.ITEM_NULL;
					items[(i << 1) + 2] = 0;
				}
				
				short[] chipped = this.chipped[layer];
				int n = chipped.length;
				for (int i = 0; i < n; ++i) {
					chipped[i] = 0;
				}
			}

			initMap();
		}

		prevRoutine = routine;
		if ((tickCounter++ % TIME_TICKS) == 0) {
			if (++time == 24 * 60) {
				time = 0;
				++day;
			}
			if (!lockdown && (time % 60 == 0 || routine == SC_LOCKDOWN)) {
				if (((time + 30) / 60) % 3 == 0) {
					// update npc inventory every 3 hours
					NPC[] chars = this.chars;
					int n = chars.length;
					for (int i = 1; i < n; ++i) {
						if (chars[i] == null) continue;
						NPC npc = chars[i];
						npc.updateItems();
						if (npc.statOpinion < 50) {
							if (NPC.rng.nextInt(2) == 0) npc.statOpinion++;
						} else if (NPC.rng.nextInt(3) == 0) {
							npc.statOpinion--;
						}
					}
					// reduce player stats
					if (NPC.rng.nextInt(3) == 0) {
						player.statStrength--;
						player.statSpeed--;
						player.statIntellect--;
					}
					// choose new sellers
					if (NPC.rng.nextInt(3) == 0) {
						for (int i = 1; i < n; ++i) {
							if (chars[i] == null) continue;
							chars[i].selling = false;
						}
						pickRandomNPC(false, true).selling = true;
						pickRandomNPC(false, true).selling = true;
					}
				}
				playerSeenByGuards = false;
				routine: {
					int routine = routineSet[time / 60];
					int prevRoutine = this.routine;
					if (prevRoutine == routine) break routine;

					switch (prevRoutine) {
					case SC_MORNING_ROLLCALL:
					case SC_AFTERNOON_ROLLCALL:
					case SC_EVENING_ROLLCALL:
						if (!playerWasOnRollcall) {
							playerWasOnRollcall = true;
							startLockdown();
							break routine;
						}
						break;
					case SC_BREAKFAST:
					case SC_LUNCH:
					case SC_EVENING_MEAL:
						if (!playerWasOnMeal) {
							playerWasOnMeal = true;
							heat += 30;
						}
						break;
					case SC_WORK_PERIOD:
						if (player.job != JOB_UNEMPLOYED && player.jobQuota < MAX_JOB_QUOTA) {
							// fire player
							jobs[player.job] = JOB_EXISTING_BIT | JOB_UNOCCUPIED;
							player.job = JOB_UNEMPLOYED;
							note = NOTE_FIRED;
//				Sound.playEffect(Sound.SFX_OPEN);
						}
						break;
					case SC_EXERCISE_PERIOD:
						if (!playerWasOnExcercise) {
							playerWasOnExcercise = true;
							heat += 30;
						}
						break;
					case SC_SHOWER_BLOCK:
						if (!playerWasOnShowers) {
							playerWasOnShowers = true;
							heat += 30;
						}
						break;
					}

					int music;
					switch (routine) {
					case SC_MORNING_ROLLCALL:
						inSolitary = false;
						music = Sound.MUSIC_ROLLCALL;
						cellsClosed = false;
						playerWasOnRollcall = false;
						shakedown1 = null;
						shakedown2 = null;
						updateDoors();
						break;
					case SC_BREAKFAST:
//		case SC_LUNCH:
					case SC_EVENING_MEAL:
						playerWasOnMeal = false;
						music = Sound.MUSIC_CANTEEN;
						break;
					case SC_WORK_PERIOD:
						music = player.job != JOB_UNEMPLOYED ? Sound.MUSIC_WORK : Sound.MUSIC_GENERIC;
						player.jobQuota = 0;
						break;
					case SC_AFTERNOON_ROLLCALL:
					case SC_EVENING_ROLLCALL:
						music = Sound.MUSIC_ROLLCALL;
						playerWasOnRollcall = false;
						shakedown1 = null;
						shakedown2 = null;
						break;
					case SC_FREE_PERIOD:
					case SC_EVENING_FREETIME:
						music = Sound.MUSIC_GENERIC;
						break;
					case SC_EXERCISE_PERIOD:
						playerWasOnExcercise = false;
						music = Sound.MUSIC_WORKOUT;
						break;
					case SC_SHOWER_BLOCK:
						playerWasOnShowers = false;
						music = Sound.MUSIC_SHOWER;
						break;
					case SC_LIGHTSOUT:
						music = Sound.MUSIC_LIGHTSOUT;
						break;
					default:
						break routine;
					}
					this.routine = routine;
					routineHeatCooldown = TPS * 20;
					updateDoors();
					Sound.stopEffect();
					Sound.playEffect(Sound.SFX_BELL);
					Sound.playMusic(music);
				}
			} else {
				if (!cellsClosed && (time == 1 || (time >= 23 * 60 + 20 && (bedDummyPlaced || player.isInZone(ZONE_PLAYER_CELL))))) {
					cellsClosed = true;
					updateDoors();
					Sound.playEffect(Sound.SFX_RUMBLE);
				}
				if (lockdown) {
					if (time % 60 == 0) {
						updateDoors();
					}
					if (guardsDown >= (guards * 4) / 5) {
						if (!entranceOpen) {
							entranceOpen = true;
							updateDoors();
							note = NOTE_RIOT;
							Sound.playEffect(SFX_OPEN);
						}
					} else if (guardsDown <= 1 && playerSeenByGuards) {
						lockdown = false;
						entranceOpen = false;
						updateDoors();
					}
				}
			}

			if (((USE_M3G && globalVertexBuffer != null) || (USE_MASCOT_CAPSULE && globalColors != null))
					&& time >= 7 * 60 && time <= 21 * 60 + 128) {
				update3DLightingColor();
			}
		}
		if (willLockdown) {
			routine = SC_LOCKDOWN;
			willLockdown = false;
			lockdown = true;
		}

		// tick effects

		for (int i = 0; i < MAP_EFFECTS_COUNT; ++i) {
			if (effects[(i << 2) | 1] != 0) {
				int effect = effects[i << 2];
				if (--effects[(i << 2) | 1] == 0 &&
						((effect >= 195 && effect < 195 + 4) || (effect >= 240 && effect < 240 + 4)
						|| (effect >= 208 && effect < 208 + 7) || (effect >= 224 && effect < 224 + 4)
						|| (effect >= 192 && effect < 192 + 2))) {
					effects[(i << 2) | 1] = 2;
					effects[i << 2]++;
				}
			}
		}

		for (int i = 0; i < HIT_MARKERS_COUNT; ++i) {
			if (hitMarkers[(i << 2) | 1] == 0) {
				continue;
			}
			--hitMarkers[(i << 2) | 1];
		}

		if (animateHeat != 0) --animateHeat;
		if (heatTimer != 0) --heatTimer;
		if (routineHeatCooldown != 0) --routineHeatCooldown;

		int tick = tickCounter;

		// tick characters
		{
			long l = System.currentTimeMillis();

			player.tickPlayer(tick);

			NPC[] chars = this.chars;
			int n = chars.length;
			for (int i = 0; i < n; ++i) {
				if (chars[i] == null) continue;
				if (i != 0) chars[i].tickAI(tick);
				chars[i].tick();
			}

			l = (System.currentTimeMillis() - l);
			if (l > npcLag) npcLag = (int) l;
		}

		// sort characters for rendering, so that southern will be rendered on top

		if ((tick & 7) == 0) sortRenderChars(renderChars);

		if (lockdown && tick % TPS == 0) {
			if (lockdownTimer == 0) {
				note = NOTE_SOLITARY;
				solitaryReason = REASON_BACKUP;
				return;
			}
			--lockdownTimer;
		}

		// TODO items decay
//		final int size = width * height;
//		for (int i = 0; i < size; ++i) {
//			int item = droppedItems[i];
//			if (item != Items.ITEM_NULL) {
//
//			}
//		}

		if (day == 0 && tick == TPS) {
			// welcome note
			note = NOTE_WELCOME;
			Sound.playEffect(Sound.SFX_OPEN);
		}
	}

	private static void sortRenderChars(NPC[] sortedChars) {
		int n = sortedChars.length;
		for (int i = 1; i < n; ++i) {
			NPC npc = sortedChars[i];
			if (npc == null) continue;

			int y = npc.y - ((npc.animation == NPC.ANIM_STUNNED || npc.animation == NPC.ANIM_LYING) ? 10000 : 0);
			int j = i;
			while (j > 0) {
				NPC t = sortedChars[j - 1];
				if (t == null) break;
				if (t.y - ((t.animation == NPC.ANIM_STUNNED || t.animation == NPC.ANIM_LYING) ? 10000 : 0) <= y)
					break;

				sortedChars[j--] = t;
			}
			sortedChars[j] = npc;
		}
	}

	int getBreakProgress(int x, int y, int layer) {
		short[] chipped = this.chipped[layer];
		int n = chipped[0];
		short pos = (short) ((x & 0xFF) | ((y & 0xFF) << 8));

		for (int i = 0; i < n; ++i) {
			if (chipped[(i << 1) + 2] == pos) {
				return chipped[(i << 1) + 1] & 0xFF;
			}
		}

		return 0;
	}

	void setBreakProgress(int x, int y, int layer, int p) {
		short[] chipped = this.chipped[layer];
		byte t = tiles[layer][y * width + x];
		int sprite;
		if (layer == LAYER_VENT) {
			sprite = 0;
		} else if (layer == LAYER_UNDERGROUND) {
			// can be rock or timber brace
			sprite = p >= 120 ? 65 : p == 101 ? 87 : p == 100 ? 64 : 0;
		} else if (p == 101) {
			// poster
			sprite = 84;
		} else if (!isDiggable(t) || t < 0) {
			sprite = 0;
		} else if (p == 0) {
//			sprite = isFloor(t) ? 73 : 72;
			sprite = 73;
		} else if (p < 25) {
			sprite = 71;
		} else if (p < 50) {
			sprite = 70;
		} else if (p < 75) {
			sprite = 69;
		} else if (p < 100) {
			sprite = 68;
		} else {
			sprite = 67;
		}

		short v = (short) ((p & 0xFF) | (sprite << 8));
		short pos = (short) ((x & 0xFF) | ((y & 0xFF) << 8));

		for (;;) {
			int n = (chipped.length - 1) >> 1;
			for (int i = 0; i < n; ++i) {
				if (chipped[(i << 1) + 2] == pos) {
					chipped[(i << 1) + 1] = v;
					return;
				}
				if (chipped[(i << 1) + 1] == 0 && chipped[(i << 1) + 2] == 0) {
					chipped[(i << 1) + 1] = v;
					chipped[(i << 1) + 2] = pos;
					chipped[0]++;
					return;
				}
			}

			chipped = new short[(chipped.length - 1) * 2];
			System.arraycopy(this.chipped[layer], 0, chipped, 0, this.chipped[layer].length);
			this.chipped[layer] = chipped;
		}
	}

	void breakWall(int x, int y, int layer) {
		int pos = x + y * width;
		setBreakProgress(x, y, layer, 100);
		if (layer == LAYER_VENT) {
			int obj = getObjectIdxAt(x, y, layer);
			if (objects[layer][obj + 1] == Objects.VENT_SLATS) {
				solid[layer][pos] = COLL_NONE;
				objects[layer][obj + 2] |= 1 << 12;
			} else {
				objects[layer][obj + 2] = (short) (81 | (1 << 8) | (1 << 10));
			}
			return;
		}
		tiles[layer][pos] = (byte) -tiles[layer][pos];
		solid[layer][pos] = COLL_DIGGED_WALL;
		if (USE_TILED_LAYER) {
			tiledLayer[layer].setCell(x, y, 13);
		}
	}

	void openCheckpoint() {
		int i = 0;
		for (;;) {
			i = findObject(Objects.DOOR_JUNGLE_ENTRANCE, LAYER_GROUND, i);
			if (i == -1) break;
			objects[LAYER_GROUND][i + 2] |= 1 << 12;
			solid[LAYER_GROUND][objects[LAYER_GROUND][i + 3] + objects[LAYER_GROUND][i + 4] * width] = COLL_NONE;
			i += 4;
		}

		checkpointOpen = true;
	}

	// endregion Map

	// region Map render

	void paintMap(Graphics g, int viewX, int viewY, int viewWidth, int viewHeight, int layer) {
		int viewCols = (viewWidth / TILE_SIZE) + 2, viewRows = (viewHeight / TILE_SIZE) + 2;
		int width = this.width, height = this.height;

		Profiler.beginRenderSection(Profiler.RENDER_BG);

		{
			int xr = viewX % TILE_SIZE, yr = viewY % TILE_SIZE;
			int viewx = viewX - xr;
			int viewy = viewY - yr;
			int xoff = viewx / TILE_SIZE, yoff = viewy / TILE_SIZE;

			Image tilesImg = tilesTexture;

			// background
			if (layer == LAYER_GROUND || layer == LAYER_UNDERGROUND) {
				int y0 = viewHeight / (TILE_SIZE * 3) + 1;
				for (int x = viewWidth / (TILE_SIZE * 3) + 1; x >= 0; --x) {
					for (int y = y0; y >= 0; --y) {
						g.drawRegion(groundTexture, layer == LAYER_UNDERGROUND ? (TILE_SIZE * 3) : 0, 0,
								TILE_SIZE * 3, TILE_SIZE * 3, 0, -xr + x * TILE_SIZE * 3, -yr + y * 48, 0);
					}
				}
			}

			Profiler.beginRenderSection(Profiler.RENDER_TILES);

			g.setColor(0);

			final boolean drawShadows = DRAW_SHADOWS && enableShadows && supportsAlpha && layer == LAYER_GROUND;
			byte[] solid = this.solid[layer];

			Image shadowImg = null;
			if (drawShadows) {
				if (NOKIAUI_SHADOWS) {
					DirectGraphics dg;
					if (g instanceof DirectGraphics) {
						dg = (DirectGraphics) g;
					} else {
						dg = DirectUtils.getDirectGraphics(g);
					}
					//noinspection ConstantValue
					if (dg != null) {
						dg.setARGBColor(SHADOW_COLOR);
					}
				} else {
					shadowImg = shadowsTexture;
				}
			}

			if (USE_TILED_LAYER) {
				tiledLayer[layer].setPosition(-viewX, -viewY);
				tiledLayer[layer].paint(g);
			}

			// tiles
			int y = -yr;
			byte[] tiles = this.tiles[layer];
			for (int i = 0; i < viewRows; ++i) {
				int x = -xr;
				y: {
					if (i + yoff < 0 || i + yoff >= height) break y;
					for (int j = 0; j < viewCols; ++j) {
						int pos = j + xoff + (i + yoff) * width;
						x: {
							if (j + xoff < 0 || j + xoff >= width) break x;

//							if (layer == LAYER_VENT) {
//								g.drawRegion(shadowsTexture, 0, 0, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
//							}

							if (!USE_TILED_LAYER) {
								byte tile = tiles[pos];
								if (tile != 0) {
									if (tile < 0) {
										g.setColor(0);
										g.fillRect(x, y, TILE_SIZE, TILE_SIZE);
									} else if (tile != 100 && tile != 96 && tile != 92) {
										--tile;
										g.drawRegion(tilesImg, (tile % 4) * TILE_SIZE, (tile / 4) * TILE_SIZE, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
									}
								}
							}

							// wall shadows
							if (drawShadows && i + yoff > 1 && j + xoff > 1) {
								byte s = solid[pos];
								if (s != COLL_SOLID && s != COLL_SOLID_TRANSPARENT && s != COLL_WALL_INTERACT) {
									byte t = solid[j + xoff + (i + yoff - 1) * width];
									byte l = solid[j + xoff - 1 + (i + yoff) * width];
									byte tl = solid[j + xoff - 1 + (i + yoff - 1) * width];
									if (NOKIAUI_SHADOWS) {
										if ((t & COLL_BIT_CAST_SHADOW) != 0) {
											if ((tl & COLL_BIT_CAST_SHADOW) == 0) {
												g.fillTriangle(x, y, x + TILE_SIZE, y, x + TILE_SIZE, y + TILE_SIZE);
											} else {
												g.fillRect(x, y, TILE_SIZE, TILE_SIZE);
											}
										} else if ((l & COLL_BIT_CAST_SHADOW) != 0) {
											if ((tl & COLL_BIT_CAST_SHADOW) == 0) {
												g.fillTriangle(x, y, x, y + TILE_SIZE, x + TILE_SIZE, y + TILE_SIZE);
											} else {
												g.fillRect(x, y, TILE_SIZE, TILE_SIZE);
											}
										} else if ((tl & COLL_BIT_CAST_SHADOW) != 0) {
											g.fillRect(x, y, TILE_SIZE, TILE_SIZE);
										}
									} else {
										if ((t & COLL_BIT_CAST_SHADOW) != 0) {
											if ((tl & COLL_BIT_CAST_SHADOW) == 0) {
												g.drawRegion(shadowImg, TILE_SIZE * 2, 0, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
											} else {
												g.drawRegion(shadowImg, 0, 0, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
											}
										} else if ((l & COLL_BIT_CAST_SHADOW) != 0) {
											if ((tl & COLL_BIT_CAST_SHADOW) == 0) {
												g.drawRegion(shadowImg, TILE_SIZE, 0, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
											} else {
												g.drawRegion(shadowImg, 0, 0, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
											}
										} else if ((tl & COLL_BIT_CAST_SHADOW) != 0) {
											g.drawRegion(shadowImg, 0, 0, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
										}
									}
								}
							}

							// collision debug
//							if (solid[pos] != 0) {
//								g.setColor(0x00FF00);
//								g.drawRect(x, y, TILE_SIZE - 1, TILE_SIZE - 1);
//							}
							// tiles id debug
//							if (layer == 0) {
//								g.setColor(0xFFFFFF);
//								g.drawString(Integer.toString(tiles[pos]), x, y, 0);
//							}
						}

						x += TILE_SIZE;
					}
				}
				y += TILE_SIZE;
			}
		}

		Profiler.beginRenderSection(Profiler.RENDER_OBJECTS);

		Image objectsImg = objectsTexture;

		{
			short[] chipped = this.chipped[layer];
			int n = chipped[0];
			for (int i = 0; i < n; ++i) {
				int p = chipped[(i << 1) + 1];
				if (p == 0) {
					continue;
				}
				int sprite = p >> 8;
				if (sprite == 0) {
					continue;
				}

				int pos = chipped[(i << 1) + 2];
				int x = (pos & 0xFF) * TILE_SIZE - viewX;
				int y = ((pos >> 8) & 0xFF) * TILE_SIZE - viewY;
				if (x < -TILE_SIZE || y < -TILE_SIZE || x >= viewWidth + TILE_SIZE || y >= viewHeight + TILE_SIZE) {
					continue;
				}
				g.drawRegion(objectsImg, (sprite % TILE_SIZE) * TILE_SIZE, (sprite / TILE_SIZE) * TILE_SIZE, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
			}
		}

		// objects
		int ticks = tickCounter;
		short[] objects = this.objects[layer];
		if (objects != null) {
			int n = objects[0];
			for (int i = 0; i < n; ++i) {
				int idx = i << 2;
				int obj = objects[idx + 1] & 0xFF;
				if (obj == Objects.CONTRABAND_DETECTOR || obj == Objects.SECURITY_CAMERA) {
					// rendered on top
					continue;
				}
				int x = objects[idx + 3] * TILE_SIZE - viewX, y = objects[idx + 4] * TILE_SIZE - viewY;
				// off-screen culling
				if (x < -TILE_SIZE * 3 || y < -TILE_SIZE * 3 || x >= viewWidth + TILE_SIZE * 3 || y >= viewHeight + TILE_SIZE * 3) {
					continue;
				}
				short sprite = objects[idx + 2];
				if ((sprite & (1 << 12)) != 0) {
					continue; // hidden
				}
				// animate
				if (obj == Objects.JOB_SELECTION && (ticks / (TPS >> 1) & 1) == 1) {
					sprite++;
				} else if (obj == Objects.STASH) {
					// stash sparkles
					int a = ((ticks / (TPS >> 2)) % 8);
					if (a < 4) sprite += (short) a;
					else sprite += 3;
				} else if (obj == Objects.SHOWER) {
					sprite += (short) ((ticks / (TPS >> 3)) % 3);
				} else if (obj == Objects.OUTSIDE_DIRT) {
					sprite += (short) ((ticks / (TPS >> 1)) % 4);
				}
				int w = (sprite & (3 << 8)) >> 4, h = (sprite & (3 << 10)) >> 6;
				sprite &= 0xFF;
				g.drawRegion(objectsImg, ((sprite & 0xFF) % TILE_SIZE) * TILE_SIZE, (sprite / TILE_SIZE) * TILE_SIZE, w, h, 0, x, y - h + TILE_SIZE, 0);

				if (bedDummyPlaced && obj == Objects.PLAYER_BED) {
					g.drawRegion(objectsImg, 144, 160, w, h, 0, x, y - h + TILE_SIZE, 0);
				}
			}
		}

		// items
		{
			int[] items = this.droppedItems[layer];
			Image itemsImg = itemsTexture;
			for (int i = 0; i < items[0]; ++i) {
				int item = items[(i << 1) + 1];
				if (item == Items.ITEM_NULL) {
					continue;
				}

				int pos = items[(i << 1) + 2];
				int x = (pos & 0xFF) * TILE_SIZE - viewX;
				int y = ((pos >> 8) & 0xFF) * TILE_SIZE - viewY;
				if (x < -TILE_SIZE || y < -TILE_SIZE || x >= viewWidth + TILE_SIZE || y >= viewHeight + TILE_SIZE) {
					continue;
				}
				item = item & Items.ITEM_ID_MASK;
				g.drawRegion(itemsImg, (item % TILE_SIZE) * TILE_SIZE, (item / TILE_SIZE) * TILE_SIZE, TILE_SIZE, TILE_SIZE, 0, x, y, 0);
			}
		}

		Profiler.beginRenderSection(Profiler.RENDER_CHARACTERS);

		// characters
		NPC[] renderChars = this.renderChars;
		for (int i = 0; i < renderChars.length; ++i) {
			NPC npc = renderChars[i];
			if (npc == null || npc.layer != layer || npc.carried || npc.inCabinet) continue;
			//noinspection UnusedAssignment // wrong warning
			npc.visible = false;
			int x = (int) npc.x - viewX, y = (int) npc.y - viewY;

			// pathfind debug
//			if (npc.correctPath && npc.guard && npc.typedId < 3) {
//				g.setColor(0xFF0000);
//				int n = npc.path[0];
//				for (int t = n - (npc.pathStep << 1) - 2; t > 2; t -= 2) {
//					g.drawRect(npc.path[t] * TILE_SIZE - viewX, npc.path[t + 1] * TILE_SIZE - viewY, 15, 15);
//				}
//
//				g.setColor(0x00FFFF);
//				g.drawRect(npc.pathX * TILE_SIZE - viewX, npc.pathY * TILE_SIZE - viewY, 15, 15);
//			}

			if (x < -TILE_SIZE * 2 || y < -TILE_SIZE * 2 || x >= viewWidth || y >= viewHeight) {
				continue;
			}
			npc.visible = true;
			npc.paint(g, x, y);
		}

		Profiler.beginRenderSection(Profiler.RENDER_TOP_OBJECTS);

		// objects above character
		if (layer == LAYER_GROUND && objects != null && topObjects != null) {
			short[] topObjects = this.topObjects;
			int n = topObjects[0];
			for (int i = 0; i < n; ++i) {
				int idx = i << 1;

				int objIdx = topObjects[idx + 1];
				int x = objects[objIdx + 3] * TILE_SIZE - viewX, y = objects[objIdx + 4] * TILE_SIZE - viewY;
				// off-screen culling
				if (x < -TILE_SIZE * 3 || y < -TILE_SIZE * 3 || x >= viewWidth + TILE_SIZE * 3 || y >= viewHeight + TILE_SIZE * 3) {
					continue;
				}
				short sprite = objects[objIdx + 2];
				if ((sprite & (1 << 12)) != 0) {
					continue; // hidden
				}
				int w = (sprite & (3 << 8)) >> 4, h = (sprite & (3 << 10)) >> 6;
				sprite &= 0xFF;

				// animate
				int speed = topObjects[idx + 2];
				if (speed != 0) {
					int obj = objects[objIdx + 1] & 0xFF;
					if (obj == Objects.SECURITY_CAMERA) {
						sprite += (short) Math.abs(((ticks / speed) % 8) - 4);

						// camera vision TODO
//						if (player.layer == 0) { // TODO camera update cooldown?
//							int dx = x - px, dy = y - py;
//							if (dx * dx + dy * dy < NPC_VIEW_DISTANCE && canSee(x, y, px, py, 0)) {
//								if (player.searching || player.carry != null || player.climbed || lockdown
//										|| (player.isInZone(Map.ZONE_INMATE_CELL) && !player.isInZone(Map.ZONE_PLAYER_CELL))) {
//									// TODO alarm nearby guard to come here
//									// TODO heat timeout
////									player.heat += 10;
//								}
//							}
//						}
					} else {
						int numSprites;
						if (obj == Objects.CONTRABAND_DETECTOR) {
							numSprites = 2;
						} else {
							continue;
						}
						sprite += (short) ((ticks / speed) % numSprites);
					}
				}

				g.drawRegion(objectsImg, ((sprite & 0xFF) % TILE_SIZE) * TILE_SIZE, (sprite / TILE_SIZE) * TILE_SIZE, w, h, 0, x, y - h + TILE_SIZE, 0);
			}
		}

		// effects

		for (int i = 0; i < MAP_EFFECTS_COUNT; ++i) {
			int effect = effects[i << 2];
			if (effect != 0 && effects[(i << 2) | 1] != 0) {
				g.drawRegion(itemsTexture, ((effect & 0xFF) % TILE_SIZE) * TILE_SIZE, (effect / TILE_SIZE) * TILE_SIZE,
						TILE_SIZE, TILE_SIZE, 0,
						effects[(i << 2) | 2] - viewX, effects[(i << 2) | 3] - viewY, 0);
			}
		}

		Profiler.beginRenderSection(Profiler.RENDER_3D);

		// lights

		if (USE_M3G) {
			setup3D(g, viewWidth, viewHeight);
			if (use3D) {
				float xOffset = TILE_SIZE - viewWidth / 2f;
				float yOffset = viewHeight / 2f;
				if (DRAW_LIGHTS) {
					Transform t = transform;
					if (layer == LAYER_GROUND && lights != null) {
						short[] lights = this.lights;
						int n = lights[0];
						for (int i = 0; i < n; ++i) {
							int idx = i << 1;

							int x = lights[idx + 1] * TILE_SIZE - viewX, y = lights[idx + 2] * TILE_SIZE - viewY;
							// off-screen culling
							if (x < -TILE_SIZE * 3 || y < -TILE_SIZE * 3 || x >= viewWidth + TILE_SIZE * 3 || y >= viewHeight + TILE_SIZE * 3) {
								continue;
							}

							t.setIdentity();
							t.postTranslate(x + xOffset, yOffset - y, 5);
							graphics3D.render(lightVertexBuffer, lightStrip, lightAppearance, t);
						}
					} else if (layer == LAYER_UNDERGROUND) {
						t.setIdentity();
						t.postTranslate(0, 0, 5);
						float f = undergroundLightSize + .1f + 0.04f * (float)Math.sin(ticks * 1.5f);
						t.postScale(f, f, 1f);
						graphics3D.render(lightVertexBuffer, lightStrip, undergroundAppearance, t);
						t.setIdentity();
					}
				}

				// global lighting

				transform.setIdentity();
				if (layer == LAYER_GROUND && (player.climbed || player.layer == LAYER_VENT)) {
					// vent tint
					globalVertexBuffer.setDefaultColor(0x7F7F7F);
					graphics3D.render(globalVertexBuffer, globalStrip, globalAppearance, transform);
				} else if (layer != LAYER_UNDERGROUND
						&& (time < 7 * 60 + 128 || time > 21 * 60)
						&& (player.climbed ? layer == LAYER_VENT : layer == player.layer)) {
					globalVertexBuffer.setDefaultColor(globalLightColor);
					graphics3D.render(globalVertexBuffer, globalStrip, globalAppearance, transform);
				}

				if (pausedOverlay && layer == (player.climbed ? LAYER_VENT : player.layer)) {
					// pause tint
					globalVertexBuffer.setDefaultColor(0x7F7F7F);
					graphics3D.render(globalVertexBuffer, globalStrip, globalAppearance, transform);
				}
			}
			release3D();
		} else if (USE_MASCOT_CAPSULE) {
			setupMascot(g, viewWidth, viewHeight);
			if (use3D) {
				int xOffset = TILE_SIZE - (viewWidth >> 1);
				int yOffset = viewHeight >> 1;
				if (DRAW_LIGHTS) {
					if (layer == LAYER_GROUND && lights != null) {
						short[] lights = this.lights;
						int n = lights[0];
						for (int i = 0; i < n; ++i) {
							int idx = i << 1;

							int x = lights[idx + 1] * TILE_SIZE - viewX, y = lights[idx + 2] * TILE_SIZE - viewY;
							// off-screen culling
							if (x < -TILE_SIZE * 3 || y < -TILE_SIZE * 3 || x >= viewWidth + TILE_SIZE * 3 || y >= viewHeight + TILE_SIZE * 3) {
								continue;
							}

							mascotGraphics.renderPrimitives(lightMascotTexture,
									x + xOffset, y - yOffset,
									figureLayout, effect3d,
									com.mascotcapsule.micro3d.v3.Graphics3D.PRIMITVE_QUADS
											| com.mascotcapsule.micro3d.v3.Graphics3D.PDATA_TEXURE_COORD
											| com.mascotcapsule.micro3d.v3.Graphics3D.PATTR_BLEND_ADD,
									1,
									lightVertexCoords, lightVertexCoords,
									lightTextureCoords, lightVertexCoords);
						}
					} else if (layer == LAYER_UNDERGROUND) {
						int scale = (int) ((undergroundLightSize + .1f + 0.04f * (float)Math.sin(ticks * 1.5f)) * (TILE_SIZE * 512));
						figureLayout.setScale(scale, scale);
						mascotGraphics.renderPrimitives(undergroundMascotTexture,
								0, 0,
								figureLayout, effect3d,
								com.mascotcapsule.micro3d.v3.Graphics3D.PRIMITVE_QUADS
										| com.mascotcapsule.micro3d.v3.Graphics3D.PDATA_TEXURE_COORD
										| com.mascotcapsule.micro3d.v3.Graphics3D.PATTR_BLEND_SUB,
								1,
								lightVertexCoords, lightVertexCoords,
								lightTextureCoords, lightVertexCoords);
						figureLayout.setParallelSize(viewWidth, viewHeight);
					}
				}

				if (layer == LAYER_GROUND && (player.climbed || player.layer == LAYER_VENT)) {
					// vent tint
					mascotGraphics.renderPrimitives(null,
							0, 0,
							figureLayout, effect3d,
							com.mascotcapsule.micro3d.v3.Graphics3D.PRIMITVE_QUADS
									| com.mascotcapsule.micro3d.v3.Graphics3D.PDATA_COLOR_PER_FACE
									| com.mascotcapsule.micro3d.v3.Graphics3D.PATTR_BLEND_HALF,
							1,
							globalVertexCoords, globalVertexCoords,
							lightTextureCoords, tintColors);
				} else if (layer != LAYER_UNDERGROUND
						&& (time < 7 * 60 + 128 || time > 21 * 60)
						&& (player.climbed ? layer == LAYER_VENT : layer == player.layer)) {
					mascotGraphics.renderPrimitives(null,
							0, 0,
							figureLayout, effect3d,
							com.mascotcapsule.micro3d.v3.Graphics3D.PRIMITVE_QUADS
									| com.mascotcapsule.micro3d.v3.Graphics3D.PDATA_COLOR_PER_FACE
									| com.mascotcapsule.micro3d.v3.Graphics3D.PATTR_BLEND_SUB,
							1,
							globalVertexCoords, globalVertexCoords,
							lightTextureCoords, globalColors);
				}

				if (pausedOverlay && layer == (player.climbed ? LAYER_VENT : player.layer)) {
					// pause tint
					mascotGraphics.renderPrimitives(null,
							0, 0,
							figureLayout, effect3d,
							com.mascotcapsule.micro3d.v3.Graphics3D.PRIMITVE_QUADS
									| com.mascotcapsule.micro3d.v3.Graphics3D.PDATA_COLOR_PER_FACE
									| com.mascotcapsule.micro3d.v3.Graphics3D.PATTR_BLEND_HALF,
							1,
							globalVertexCoords, globalVertexCoords,
							lightTextureCoords, tintColors);
				}
				mascotGraphics.flush();
			}
			releaseMascot(g);
		}

		if (layer == LAYER_UNDERGROUND) {
			viewX -= g.getTranslateX();
			viewY -= g.getTranslateY();
			viewWidth = this.viewWidth;
			viewHeight = this.viewHeight;
			g.translate(-g.getTranslateX(), -g.getTranslateY());
			g.setClip(0, 0, viewWidth, viewHeight);
		}
		if (pausedOverlay) return;

		// markers
		Image markersImg = markersTexture;
		{
			for (int i = 0; i < HIT_MARKERS_COUNT; ++i) {
				if (hitMarkers[(i << 2) | 1] == 0) {
					continue;
				}
				int v = hitMarkers[i << 2];
				if (v == -109) {
					// dislike
					g.drawRegion(markersImg, 22, 0, 5, 7, Sprite.TRANS_ROT180,
							hitMarkers[(i << 2) | 2] - viewX,
							hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY, 0);
					continue;
				}
				if (v == -108) {
					// like
					g.drawRegion(markersImg, 22, 0, 5, 7, 0,
							hitMarkers[(i << 2) | 2] - viewX,
							hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY, 0);
					continue;
				}
				if (v == -107) {
					// fatigue
					g.drawRegion(markersImg, 11, 0, 5, 7, 0,
							hitMarkers[(i << 2) | 2] - viewX,
							hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY, 0);
					continue;
				}
				if (v == -106) {
					// health
					g.drawRegion(markersImg, 16, 0, 6, 6, 0,
							hitMarkers[(i << 2) | 2] - viewX,
							hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY, 0);
					continue;
				}
				if (v == -105) {
					// opinion
					g.drawRegion(markersImg, 22, 0, 5, 7, 0,
							hitMarkers[(i << 2) | 2] - viewX,
							hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY, 0);
					continue;
				}
				if (v == -104) {
					// heat
					g.drawRegion(markersImg, 27, 0, 7, 8, 0,
							hitMarkers[(i << 2) | 2] - viewX,
							hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY, 0);
					continue;
				}
				if (v < -100) {
					// -101: strength
					// -102: intellect
					// -103: speed
					int sx = v == -102 ? 15 : v == -103 ? 30 : 0;
					g.drawRegion(markersImg, sx, 23, 15, 7, 0,
							hitMarkers[(i << 2) | 2] - viewX,
							hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY, 0);
					continue;
				}
				// hits
				int sy = 9, msy = 23;
				if (v < 0) {
					v = -v;
					sy = 16;
					msy = 25;
				}
				int x = hitMarkers[(i << 2) | 2] - viewX;
				int y = hitMarkers[(i << 2) | 3] + ((hitMarkers[(i << 2) | 1] - HIT_MARKER_TIME) >> 1) - viewY;
				g.drawRegion(markersImg, 45, msy, 4, 2, 0, x, y + 3, 0);
				drawNumber(g, v, markersImg, 0, sy, 5, 7, x + 4, y);
			}
		}

		// overlay

		if ((player.climbed ? layer == LAYER_VENT : player.layer == layer)
				&& !pausedOverlay
				&& action == NPC.ACT_NONE
				&& (player.animation == NPC.ANIM_REGULAR || player.animation == NPC.ANIM_FOOD)
				&& !player.training && !player.inCabinet && !player.animatingInCabinet && !player.sitting
				&& (keyStates & (UP_PRESSED | DOWN_PRESSED | LEFT_PRESSED | RIGHT_PRESSED)) == 0) {
			// interact focus
			box: {
				int x, y;
				String s;
				boolean border = false;
				if (!updateInteractFocus) {
					if (!hasInteractFocus) break box;
					s = interactText;
					x = interactX;
					y = interactY;
					border = interactBorder;
				} else {
					updateInteractFocus = false;
					hasInteractFocus = false;
					interactBorder = false;
					int slot = selectedInventory;
					int item = slot != -1 && player.inventory[slot] != Items.ITEM_NULL ?
							player.inventory[slot] & Items.ITEM_ID_MASK : -1;

					interact: {
						if (player.climbed) {
							// vents
							int idx = player.getNearbyDirtOrVent(false);
							if (idx != -1) {
								x = this.objects[LAYER_VENT][idx + 3];
								y = this.objects[LAYER_VENT][idx + 4];
								int p = getBreakProgress(x, y, LAYER_VENT);

								if (p == 100) {
									if (item == -1) {
										s = "Up";
										break interact;
									} else if (item == Items.VENT_COVER || item == Items.FAKE_VENT_COVER) {
										s = "Put";
										break interact;
									}
									break box;
								} else if (p == 101) {
									s = "Remove cover";
									break interact;
								}

								StringBuffer sb = stringBuffer;
								sb.setLength(0);

								switch (item) {
								case Items.SCREWDRIVER:
								case Items.POWERED_SCREWDRIVER:
									s = sb.append("Unscrew (").append(100 - p).append("%)").toString();
									break interact;
								case Items.PLASTIC_KNIFE:
								case Items.STURDY_CUTTERS:
								case Items.FLIMSY_CUTTERS:
								case Items.LIGHTWEIGHT_CUTTERS:
								case Items.CUTTING_FLOSS:
								case Items.FILE:
									s = sb.append("Cut Vent (").append(100 - p).append("%)").toString();
									break interact;
								case -1:
									s = sb.append("Vent (").append(100 - p).append("%)").toString();
									break interact;
								}
							}
							break box;
						} else {
							byte b;
							switch (player.direction) {
							case NPC.DIR_RIGHT:
								x = 17;
								y = 8;
								break;
							case NPC.DIR_UP:
								x = 8;
								y = 3;
								break;
							case NPC.DIR_LEFT:
								x = -2;
								y = 8;
								break;
							case NPC.DIR_DOWN:
								x = 8;
								y = 17;
								break;
							default:
								break box;
							}
							x = (player.x + x) / TILE_SIZE;
							y = (player.y + y) / TILE_SIZE;
							if (x < 0 || y < 0 || x >= width || y >= height) break box;
							b = solid[layer][y * width + x];

							if (carryingObject != -1) {
								if (b == COLL_NONE) {
									s = null;
									border = true;
									break interact;
								}
								break box;
							}
							if (player.carry != null) break box;

							if (item == -1) {
								if (b == COLL_POSTER) {
									s = null;
									border = true;
									break interact;
								}
								if (b != COLL_NONE) {
									if (objects == null) break box;
									int idx = getObjectIdxAt(x, y, layer);
									int obj = idx == -1 ? -1 : objects[idx + 1];

									if (b == COLL_DESK) {
										if (obj == Objects.PLAYER_DESK) {
											s = "Your desk";
											break interact;
										}

										int owner = this.containers[getContainer(idx) + 1];
										if (owner < 0) {
											s = "Unoccupied Desk";
										} else {
											s = chars[owner].name.concat("s desk");
										}
										break interact;
									}
									if (b == COLL_TABLE) {
										if (obj == Objects.CUTLERY_TABLE) {
											s = "Cutlery";
											break interact;
										}
										if (obj == Objects.SERVING_TABLE) {
											s = "Food tray";
											break interact;
										}
										if (obj == Objects.TRAINING_INTERNET) {
											s = "Internet";
											break interact;
										}
									}
									if (b == COLL_SOLID_INTERACT) {
										switch (obj) {
										case Objects.TRAINING_BOOKSHELF:
											s = "Bookshelf";
											break interact;
										case Objects.CABINET:
											s = "Cabinet (hide)";
											break interact;
										case Objects.PLAYER_BED:
											s = "Your bed";
											break interact;
										case Objects.MEDICAL_BED:
											s = "Infirmary Bed";
											break interact;
										case Objects.SUN_LOUNGER:
											s = "Sun Lounger";
											break interact;
										case Objects.CHAIR:
											s = "Sit Down";
											break interact;
										case Objects.JOB_CLEANING_SUPPLIES:
											s = "Cleaning Supplies";
											break interact;
										case Objects.JOB_GARDENING_TOOLS:
											s = "Gardening Tools";
											break interact;
										case Objects.TOILET:
											s = "Dispose items";
											break interact;
										case Objects.FREEZER:
											s = "Freezer";
											break interact;
										case Objects.OVEN:
											s = "Oven";
											break interact;
										case Objects.JOB_DIRTY_LAUNDRY:
											s = "Dirty Laundry";
											break interact;
										case Objects.JOB_CLEAN_LAUNDRY:
											s = "Clean Laundry";
											break interact;
										case Objects.WASHING_MACHINE:
											s = "Washing Machine";
											break interact;
										case Objects.JOB_RAW_METAL:
											s = "Metal Supplies";
											break interact;
										case Objects.JOB_PREPARED_METAL:
											s = "License Container";
											break interact;
										case Objects.JOB_SELECTION:
											s = "Job Board";
											break interact;
										case Objects.GENERATOR:
											s = "Generator";
											break interact;
										case Objects.STASH:
											s = "Prisoner Stash";
											break interact;
										case Objects.JOB_RAW_WOOD:
											s = "Timber Supplies";
											break interact;
										case Objects.JOB_PREPARED_WOOD:
											s = "Furniture Container";
											break interact;
										case Objects.PAYPHONE:
											s = "Payphone";
											break interact;
										}
									}
									if (b == COLL_WALL_INTERACT) {
										switch (obj) {
										case Objects.SECURITY_CAMERA:
											s = "Camera";
											break interact;
										case Objects.JOB_SELECTION:
											s = "Job Board";
											break interact;
										}
									}
									if (b == COLL_GYM) {
										s = "Train";
										break interact;
									}
									if (b == COLL_NOT_SOLID_INTERACT) {
										if (obj == Objects.LADDER_UP) {
											s = "Ladder Up";
											break interact;
										}
										if (obj == Objects.LADDER_DOWN) {
											s = "Ladder Down";
											break interact;
										}
										if (obj == Objects.VENT) {
											int p = getBreakProgress(x, y, LAYER_VENT);
											if (p == 101) {
												s = "Remove cover";
												break interact;
											} else if (p == 100) {
//												if (item == Items.VENT_COVER || item == Items.FAKE_VENT_COVER) {
//													s = "Put";
//													break interact;
//												}
												s = "Down";
												break interact;
											}
										}
									}
								} else {
									item = peekItem(x, y, layer);
									if (item != Items.ITEM_NULL) {
										s = getItemName(item);
										break interact;
									}
									if (layer == LAYER_GROUND) {
										if (getBreakProgress(x, y, layer) == 100) {
											s = "Enter";
											break interact;
										}
									} else if (layer == LAYER_UNDERGROUND) {
										if (getBreakProgress(x, y, LAYER_GROUND) == 100 && getObjectIdxAt(x, y, LAYER_GROUND) == -1) {
											s = "Exit";
											break interact;
										}
									}
								}
							} else if (item == Items.HOE || item == Items.MOP || item == Items.BROOM) {
								if (objects == null) break box;
								int idx = player.getNearbyDirtOrVent(true);
								if (idx != -1) {
									int obj = objects[idx + 1];
									if ((obj == Objects.OUTSIDE_DIRT && item == Items.HOE)
											|| (obj == Objects.FLOOR_DIRT && item != Items.HOE)) {
										s = "Clean";
										break interact;
									}
								}
								break box;
							} else if (item == Items.POSTER || item == Items.FAKE_FENCE
									|| item == Items.FAKE_WALL_BLOCK || item == Items.WALL_BLOCK) {
								if (b == COLL_DIGGED_WALL) {
									border = true;
									s = null;
									break interact;
								}
								break box;
							} else if (item == Items.TIMBER_BRACE) {
								if (layer == LAYER_UNDERGROUND && getBreakProgress(x, y, layer) == 100) {
									border = true;
									s = null;
									break interact;
								}
								break box;
							} else if (item == Items.DIRT || item == Items.SAND) {
								if (layer == LAYER_GROUND && isDiggable(tiles[layer][y * width + x])
										&& getBreakProgress(x, y, layer) != 0) {
									border = true;
									s = null;
									break interact;
								}
								break box;
							} else if (item == Items.BOOK || item == Items.LETTER) {
								int idx = getObjectIdxAt(x, y, layer);
								int obj = idx == -1 ? -1 : objects[idx + 1];

								if (b == COLL_DESK) {
									if (obj == Objects.PLAYER_DESK) {
										s = "Your desk";
										break interact;
									}

									int owner = this.containers[getContainer(idx) + 1];
									if (owner < 0) {
										s = "Unoccupied Desk";
									} else {
										s = chars[owner].name.concat("s desk");
									}
									break interact;
								}
								break box;
							} else {
								byte t = layer == LAYER_VENT && objects != null
										&& (objects[getObjectIdxAt(x, y, layer) + 1] & 0xFF) == Objects.VENT_SLATS
										? -1 : tiles[layer][y * width + x];
								border = true;

								// TODO optimize
								int p = getBreakProgress(x, y, layer);
								if (p != 100 || layer == LAYER_UNDERGROUND) {
									StringBuffer sb = stringBuffer;
									sb.setLength(0);

									switch (item) {
									// both chipping and digging
									case Items.STURDY_SHOVEL:
									case Items.MULTITOOL:
									case Items.STURDY_PICKAXE:
									case Items.LIGHTWEIGHT_SHOVEL:
									case Items.FLIMSY_SHOVEL:
									case Items.LIGHTWEIGHT_PICKAXE:
									case Items.FLIMSY_PICKAXE:
										if (b == COLL_SOLID && (t == 21 || t == 25)) {
											s = sb.append("Chip Wall (").append(100 - p).append("%)").toString();
											break interact;
										}
										if (layer == LAYER_GROUND && b == COLL_NONE && isDiggable(t)) {
											s = sb.append("Dig (").append(p).append("%)").toString();
											break interact;
										}
										if (layer == LAYER_UNDERGROUND) {
											if (t == 0) {
												s = sb.append("Dig (").append(p).append("%)").toString();
												break interact;
											}
											if (b == COLL_SOLID && t == 100) {
												s = sb.append("Chip Stone (").append(p - 120).append("%)").toString();
												break interact;
											}
											if (b == COLL_NONE && p == 100
													&& isDiggable(tiles[LAYER_GROUND][y * width + x])
													&& getObjectIdxAt(x, y, LAYER_GROUND) == -1) {
												p = getBreakProgress(x, y, LAYER_GROUND);
												if (p == 100) break box;
												s = sb.append("Dig Up (").append(p).append("%)").toString();
												break interact;
											}
										}
										break box;
									// chipping and unscrewing
									case Items.POWERED_SCREWDRIVER:
									case Items.SCREWDRIVER:
										if (layer == LAYER_VENT && t == -1) {
											s = sb.append("Slats (").append(100 - p).append("%)").toString();
											break interact;
										}
										if (b == COLL_SOLID && (t == 21 || t == 25)) {
											s = sb.append("Chip Wall (").append(100 - p).append("%)").toString();
											break interact;
										}
										if (layer == LAYER_UNDERGROUND && b == COLL_SOLID && t == 100) {
											s = sb.append("Chip Stone (").append(p - 120).append("%)").toString();
											break interact;
										}
										break box;
									// chipping
									case Items.CROWBAR:
									case Items.PLASTIC_FORK:
										if (b == COLL_SOLID && (t == 21 || t == 25)) {
											s = sb.append("Chip Wall (").append(100 - p).append("%)").toString();
											break interact;
										}
										if (layer == LAYER_UNDERGROUND && b == COLL_SOLID && t == 100) {
											s = sb.append("Chip Stone (").append(p - 120).append("%)").toString();
											break interact;
										}
										break box;
									// cutting
									case Items.PLASTIC_KNIFE:
									case Items.STURDY_CUTTERS:
									case Items.FLIMSY_CUTTERS:
									case Items.LIGHTWEIGHT_CUTTERS:
									case Items.CUTTING_FLOSS:
									case Items.FILE:
										if (layer == LAYER_VENT && t == -1) {
											s = sb.append("Cut Slats (").append(100 - p).append("%)").toString();
											break interact;
										}
										if (t == 23) {
											s = sb.append("Cut Bars (").append(100 - p).append("%)").toString();
											break interact;
										}
										if (t == 77 || t == 81) {
											s = sb.append("Cut Fence (").append(100 - p).append("%)").toString();
											break interact;
										}
										break box;
									// digging
									case Items.TROWEL:
									case Items.PLASTIC_SPOON:
										if (layer == LAYER_GROUND && b == COLL_NONE && isDiggable(t)) {
											s = sb.append("Dig (").append(p).append("%)").toString();
											break interact;
										}
										if (layer == LAYER_UNDERGROUND) {
											if (t == 0) {
												s = sb.append("Dig (").append(p).append("%)").toString();
												break interact;
											}
											if (b == COLL_SOLID && t == 100) {
												s = sb.append("Chip Stone (").append(p - 120).append("%)").toString();
												break interact;
											}
											if (b == COLL_NONE && p == 100
													&& isDiggable(tiles[LAYER_GROUND][y * width + x])
													&& getObjectIdxAt(x, y, LAYER_GROUND) == -1) {
												p = getBreakProgress(x, y, LAYER_GROUND);
												if (p == 100) break box;
												s = sb.append("Dig Up (").append(p).append("%)").toString();
												break interact;
											}
										}
										break box;
									}
								}
							}

							if (carryingObject == -1 && player.carry == null) {
								x = (player.x + 7) / TILE_SIZE;
								y = (player.y + 7) / TILE_SIZE;
								if (x < 0 || y < 0 || x >= width || y >= height) break box;
								b = solid[layer][y * width + x];
								if (b == COLL_NOT_SOLID_INTERACT) {
									if (objects == null) break box;
									int idx = getObjectIdxAt(x, y, layer);
									int obj = idx == -1 ? -1 : objects[idx + 1];
									if (obj == Objects.LADDER_UP && item == -1) {
										s = "Ladder Up";
										break interact;
									}
									if (obj == Objects.LADDER_DOWN && item == -1) {
										s = "Ladder Down";
										break interact;
									}
									if (obj == Objects.VENT) {
										int p = getBreakProgress(x, y, LAYER_VENT);
										if (p == 101) {
											s = "Remove cover";
											break interact;
										} else if (p == 100) {
											if (item == Items.VENT_COVER || item == Items.FAKE_VENT_COVER) {
												s = "Put";
												break interact;
											}
											s = "Down";
											break interact;
										}
									}
								}
								if (b == COLL_NONE && item == -1) {
									int droppedItem = peekItem(x, y, layer);
									if (droppedItem != Items.ITEM_NULL) {
										s = getItemName(droppedItem);
										break interact;
									}
									if (layer == LAYER_GROUND) {
										if (getBreakProgress(x, y, layer) == 100) {
											s = "Enter";
											break interact;
										}
									} else if (layer == LAYER_UNDERGROUND) {
										if (getBreakProgress(x, y, LAYER_GROUND) == 100 && getObjectIdxAt(x, y, LAYER_GROUND) == -1) {
											s = "Exit";
											break interact;
										}
									}
								}
							}
							break box;
						}
					}
					if (x != -1) {
						hasInteractFocus = true;
						interactX = x;
						interactY = y;
						interactText = s;
						interactBorder = border;
					}
				}

				if (x == -1) break box;

				x = x * TILE_SIZE - viewX;
				y = y * TILE_SIZE - viewY;

				// TODO
				if (border) {
					g.setColor(0xFFFFFF);
					g.drawRect(x, y, TILE_SIZE - 1, TILE_SIZE - 1);
				}
				if (player.direction == NPC.DIR_DOWN) {
					y += 20;
				} else {
					y -= 14;
				}

				if (s != null) {
					fontColor = FONT_COLOR_GREY_B4;
					int tw = textWidth(s, FONT_REGULAR);
					g.setColor(0x212121);
					g.fillRect(x + 8 - (tw >> 1) - 3, y - 3, tw + 6, 15);
					g.setColor(0);
					g.drawRect(x + 8 - (tw >> 1) - 3, y - 3, tw + 6, 15);
					drawText(g, s, x + 8 - (tw >> 1), y, FONT_REGULAR);
				}
			}
		}

		// characters dialogs
		int fh = fontCharHeight[FONT_REGULAR];
		for (int i = 0; i < renderChars.length; ++i) {
			NPC npc = renderChars[i];
			if (npc == null || npc.layer != layer || !npc.visible) continue;

			int x = (int) npc.x - viewX, y = (int) npc.y - viewY;
			if ((((ticks + npc.id * 3) >> 5) & 1) == 0) {
				if (npc.selling) g.drawRegion(markersImg, 0, 0, 7, 8, 0, x + 4, y - 8, 0);
				else if (npc.asking) g.drawRegion(markersImg, 7, 0, 4, 9, 0, x + 6, y - 8, 0);
			}
			if (npc.dialog != null) {
				String[] r = npc.dialogRender;
				if (npc.dialogNeedLayout) {
					npc.dialogNeedLayout = false;
					r = npc.dialogRender = getStringArray(r, npc.dialog, 160, FONT_REGULAR);
					npc.dialogW = splitResultWidth;
					npc.dialogH = splitResultCount * fh + 5;
				}
				int w = npc.dialogW;
				int h = npc.dialogH;
				fontColor = FONT_COLOR_BLACK;
				g.setColor(!npc.ai ? 0xFFFF57 :
						npc.bodyId == Textures.GUARD || npc.bodyId == Textures.CHECKPOINT_GUARD? 0xA9E6FC : 0xFFFFFF);
				g.fillRect(x + 8 - (w >> 1) - 3, y - 3 - h, w + 6, h);
				g.setColor(0);
				g.drawRect(x + 8 - (w >> 1) - 3, y - 3 - h, w + 6, h);
				int ty = 0;
				int lines = r.length;
				for (int j = 0; j < lines; ++j) {
					String s = r[j];
					if (s == null) break;
					int lw = textWidth(s, FONT_REGULAR);
					drawText(g, s, x + 8 - (lw >> 1), y - h + ty, FONT_REGULAR);
					ty += fh;
				}
				fontColor = FONT_COLOR_WHITE;
			}
			if (interactNPC == npc && npc.name != null) {
				String s = npc.name;
				fontColor = npc.bodyId == Textures.GUARD ? FONT_COLOR_LIGHTBLUE : FONT_COLOR_YELLOW;
				int w = textWidth(s, FONT_REGULAR);
				drawText(g, s, x + 8 - (w >> 1), y + 15, FONT_REGULAR);
				fontColor = FONT_COLOR_WHITE;
			}

			if (player.chaseTarget == npc) {
				// hp bar
				g.setColor(0xFF0000);
				g.drawRect(x - 1, y - 1, TILE_SIZE + 2, TILE_SIZE + 2);
				g.drawRect(x + (TILE_SIZE >> 1) - 12, y + TILE_SIZE + 3, 23, 6);
				int w = (npc.health * 20) / (npc.statStrength >> 1);
				if (w > 0) {
					g.fillRect(x + 8 - 10, y + 21, w, 3);
				}
			}
		}

		// zones debug
//		int[] zones = this.zones;
//		int n = zones[0];
//		for (int i = 0; i < n; ++i) {
//			int idx = i * 5 + 1;
//			g.setColor(0xFFFFFF);
//			g.drawString(Integer.toString(zones[idx + 4]), zones[idx] - viewX + 2, zones[idx + 1] - viewY + 2, 0);
//			g.setColor(0x00FF00);
//			g.drawRect(zones[idx] - viewX, zones[idx + 1] - viewY, zones[idx + 2] - zones[idx], zones[idx + 3] - zones[idx + 1]);
//		}
	}
	// endregion Map render

	// region 3D
	static Image2D light3dTexture;
	static Image2D underground3dTexture;

	Graphics3D graphics3D;
	Transform cameraTransform;
	Camera camera;

	Transform transform;

	VertexBuffer lightVertexBuffer;
	TriangleStripArray lightStrip;
	Appearance lightAppearance;
	VertexBuffer undergroundVertexBuffer;
	Appearance undergroundAppearance;

	VertexBuffer globalVertexBuffer;
	TriangleStripArray globalStrip;
	Appearance globalAppearance;

	int globalLightColor;

	boolean update3DSize;

	private void setup3D(Graphics g, int viewWidth, int viewHeight) {
		if (!use3D && !nokiaE6) return;

		try {
			if (graphics3D == null) {
				graphics3D = Graphics3D.getInstance();
			}

			// init camera
			if (camera == null) {
				cameraTransform = new Transform();
				cameraTransform.postTranslate(0, 0, 10.0f);
				camera = new Camera();
				transform = new Transform();
				update3DSize = true;
			}
			if (update3DSize) {
				update3DSize = false;
				camera.setParallel(viewHeight, (float) viewWidth / (float) viewHeight, 0.1f, 100.0f);
			}

			// init light sprite
			if (DRAW_LIGHTS && lightVertexBuffer == null) {
				short[] vertices = {
						(short) -TILE_SIZE * 2, (short) -TILE_SIZE * 2, 0,
						(short) TILE_SIZE * 2,  (short) -TILE_SIZE * 2, 0,
						(short) TILE_SIZE * 2,  (short) TILE_SIZE * 2,  0,
						(short) -TILE_SIZE * 2, (short) TILE_SIZE * 2,  0
				};

				int[] strips = { 0, 1, 3, 2 };
				int[] stripLengths = { 4 };

				short[] texCoords = {
						0, 255,
						255, 255,
						255, 0,
						0, 0
				};

				VertexArray vertArray = new VertexArray(vertices.length / 3, 3, 2);
				vertArray.set(0, vertices.length / 3, vertices);

				VertexArray texArray = new VertexArray(texCoords.length / 2, 2, 2);
				texArray.set(0, texCoords.length / 2, texCoords);

				lightVertexBuffer = new VertexBuffer();
				lightVertexBuffer.setPositions(vertArray, 1f, null);
				lightVertexBuffer.setTexCoords(0, texArray, 1.0f/255.0f, null);
				lightVertexBuffer.setDefaultColor(0xFFFFFFFF);

				lightStrip = new TriangleStripArray(strips, stripLengths);

				Texture2D tex = new Texture2D(light3dTexture);
				tex.setBlending(Texture2D.FUNC_REPLACE);
				tex.setFiltering(Texture2D.FILTER_NEAREST, Texture2D.FILTER_NEAREST);

				lightAppearance = new Appearance();
				lightAppearance.setTexture(0, tex);

				CompositingMode cm = new CompositingMode();
				cm.setBlending(CompositingMode.ALPHA_ADD);
				cm.setAlphaThreshold(0f);
				cm.setDepthTestEnable(false);
				cm.setDepthWriteEnable(false);
				cm.setAlphaWriteEnable(false);
				lightAppearance.setCompositingMode(cm);

				PolygonMode pm = new PolygonMode();
				pm.setShading(PolygonMode.SHADE_FLAT);
				pm.setCulling(PolygonMode.CULL_BACK);
				pm.setPerspectiveCorrectionEnable(false);
				lightAppearance.setPolygonMode(pm);

				undergroundVertexBuffer = new VertexBuffer();
				undergroundVertexBuffer.setPositions(vertArray, viewHeight, null);
				undergroundVertexBuffer.setTexCoords(0, texArray, 1.0f/255.0f, null);
				undergroundVertexBuffer.setDefaultColor(0xFFFFFFFF);

				tex = new Texture2D(underground3dTexture);
				tex.setBlending(Texture2D.FUNC_REPLACE);
				tex.setFiltering(Texture2D.FILTER_NEAREST, Texture2D.FILTER_NEAREST);

				undergroundAppearance = new Appearance();
				undergroundAppearance.setTexture(0, tex);
				undergroundAppearance.setPolygonMode(pm);

				cm = new CompositingMode();
				cm.setBlending(CompositingMode.MODULATE);
				cm.setAlphaThreshold(0f);
				cm.setDepthTestEnable(false);
				cm.setDepthWriteEnable(false);
				cm.setAlphaWriteEnable(false);
				undergroundAppearance.setCompositingMode(cm);
			}

			// init global lighting quad
			if (globalStrip == null) {
				short[] vertices = {
						(short) -viewWidth, (short) -viewHeight, 0,
						(short) viewWidth,  (short) -viewHeight, 0,
						(short) viewWidth,  (short) viewHeight, 0,
						(short) -viewWidth, (short) viewHeight, 0
				};

				int[] strips = { 0, 1, 3, 2 };
				int[] stripLengths = { 4 };

				VertexArray vertArray = new VertexArray(vertices.length / 3, 3, 2);
				vertArray.set(0, vertices.length / 3, vertices);

				globalVertexBuffer = new VertexBuffer();
				globalVertexBuffer.setPositions(vertArray, 0.5f, null);

				globalStrip = new TriangleStripArray(strips, stripLengths);

				globalAppearance = new Appearance();

				CompositingMode cm = new CompositingMode();
				cm.setBlending(CompositingMode.MODULATE);
				cm.setDepthTestEnable(false);
				cm.setDepthWriteEnable(false);
				cm.setAlphaWriteEnable(false);
				globalAppearance.setCompositingMode(cm);

				PolygonMode pm = new PolygonMode();
				pm.setShading(PolygonMode.SHADE_FLAT);
				pm.setCulling(PolygonMode.CULL_BACK);
				pm.setPerspectiveCorrectionEnable(false);
				globalAppearance.setPolygonMode(pm);

				update3DLightingColor();
			}

			graphics3D.bindTarget(g, false, 0);
			graphics3D.setCamera(camera, cameraTransform);
		} catch (Throwable e) {
			e.printStackTrace();
			use3D = false;
		}
	}

	private void release3D() {
		if (graphics3D == null) return;
		graphics3D.releaseTarget();
	}

	private void update3DLightingColor() {
		int add = 0;
		if (time > 7 * 60 && time < 7 * 60 + 128) {
			add = 128 - time + 7 * 60;
		} else if (time > 21 * 60 && time < 21 * 60 + 128) {
			add = time - 21 * 60;
		} else if (time <= 7 * 60 || time >= 23 * 60) {
			add = 128;
		}

		if (USE_M3G) {
			globalLightColor = ((255 - ((add * 255 * 390) >> 16)) << 16)
					| ((255 - ((add * 255 * 385) >> 16)) << 8)
					| (255 - ((add * 255 * 260) >> 16));
		} else if (USE_MASCOT_CAPSULE) {
			if (globalColors == null) {
				globalColors = new int[4];
				tintColors = new int[4];
			}
			int color = (((add * 170 * 390) >> 16) << 16)
					| (((add * 170 * 387) >> 16) << 8)
					| ((add * 170 * 270) >> 16);
			globalColors[0] = globalColors[1] = globalColors[2] = globalColors[3] = color;
		}
	}

	// endregion 3D

	// region Mascot 3D

	static com.mascotcapsule.micro3d.v3.Texture lightMascotTexture;
	static com.mascotcapsule.micro3d.v3.Texture undergroundMascotTexture;

	com.mascotcapsule.micro3d.v3.Graphics3D mascotGraphics;
	FigureLayout figureLayout;
	Effect3D effect3d;
	AffineTrans affineTrans;
	boolean mascotBound;

	int[] lightVertexCoords;
	int[] lightTextureCoords;
	int[] globalVertexCoords;
	int[] globalColors;
	int[] tintColors;

	private void setupMascot(Graphics g, int viewWidth, int viewHeight) {
		if (!use3D) return;

		try {
			if (mascotGraphics == null) {
				mascotGraphics = new com.mascotcapsule.micro3d.v3.Graphics3D();
				figureLayout = new FigureLayout();
				effect3d = new Effect3D();
				effect3d.setTransparency(true);

				lightVertexCoords = new int[] {
						-TILE_SIZE * 2, -TILE_SIZE * 2, 0,
						TILE_SIZE * 2,  -TILE_SIZE * 2, 0,
						TILE_SIZE * 2,  TILE_SIZE * 2,  0,
						-TILE_SIZE * 2, TILE_SIZE * 2,  0
				};

				lightTextureCoords = new int[]{
						0, 64,
						64, 64,
						64, 0,
						0, 0
				};

				globalVertexCoords = new int[] {
						-viewWidth / 2, -viewHeight / 2, 0,
						viewWidth / 2,  -viewHeight / 2, 0,
						viewWidth / 2,  viewHeight / 2, 0,
						-viewWidth / 2, viewHeight / 2, 0
				};

				affineTrans = new AffineTrans();
				affineTrans.setIdentity();
				figureLayout.setAffineTrans(affineTrans);

				update3DLightingColor();
			}
			figureLayout.setCenter(this.viewWidth >> 1, this.viewHeight >> 1);
			figureLayout.setParallelSize(viewWidth, viewHeight);
			mascotGraphics.bind(g);
			mascotBound = true;
		} catch (Throwable e) {
			use3D = false;
		}
	}

	private void releaseMascot(Graphics g) {
		if (mascotGraphics == null || !mascotBound) return;
		mascotGraphics.release(g);
		mascotBound = false;
	}

	// endregion Mascot 3D

	// region Map items

	int[][] droppedItems; // {count, [item, pos], ...} for each layer

	void addItem(int x, int y, int item, int layer) {
		int[] items = droppedItems[layer];

		for (;;) {
			int n = (items.length - 1) >> 1;
			for (int i = 0; i < n; ++i) {
				if (items[(i << 1) + 1] == Items.ITEM_NULL) {
					items[(i << 1) + 1] = item;
					if (items[(i << 1) + 2] != -1) items[0]++;
					items[(i << 1) + 2] = (x & 0xFF) | ((y & 0xFF) << 8);
					return;
				}
			}

			items = new int[(items.length - 1) * 2];
			System.arraycopy(droppedItems[layer], 0, items, 0, droppedItems[layer].length);
			droppedItems[layer] = items;
		}
	}

	int peekItem(int x, int y, int layer) {
		int[] items = droppedItems[layer];
		int n = items[0];
		int pos = (x & 0xFF) | ((y & 0xFF) << 8);

		for (int i = 0; i < n; ++i) {
			if (items[(i << 1) + 2] == pos) {
				return items[(i << 1) + 1] & Items.ITEM_MASK;
			}
		}

		return Items.ITEM_NULL;
	}

	int deleteItem(int x, int y, int layer) {
		int[] items = droppedItems[layer];
		int n = items[0];
		int pos = (x & 0xFF) | ((y & 0xFF) << 8);

		for (int i = 0; i < n; ++i) {
			if (items[(i << 1) + 2] == pos) {
				int item = items[(i << 1) + 1];
				items[(i << 1) + 1] = Items.ITEM_NULL;
				items[(i << 1) + 2] = -1;
				return item;
			}
		}
		return Items.ITEM_NULL;
	}

	// endregion Map items

	// region Map zones

	int[] zones; // int[4] {[x,y,x1,x2], ... for ZONE_COUNT-1}

	boolean isInZone(int x, int y, int zone) {
		zone = (zone - 1) << 2;
		return x >= zones[zone] && x <= zones[zone + 2] &&
				y >= zones[zone + 1] && y <= zones[zone + 3];
	}

	// endregion Map zones

	// region Map objects

	short[][] objects; // {count, [object, sprite, x, y], ...} for each layer
	short[] topObjects; // {count, [objectIdx, animation], ...}
	short[] lights; // {count, [x, y], ...}
	short[] dirt; // {[x, y, idx], ...}

	int[] containers; // {count, [objectIdx, owner/type, itemsCount, items...], ... }

	// inmate waypoints
	short[] roamPositions;
	short[] rollcallPositions;
	short[] canteenServingPositions;
	short[] canteenSeatsPositions;
	short[] showerPositions;
	short[] gymPositions;

	// guard waypoints
	short[] guardRoamPositions;
	short[] guardRollcallPositions;
	short[] guardCanteenPositions;
	short[] guardGymPositions;
	short[] guardShowerPositions;
	short[] guardBeds;

	int nextDirtPos;

	void updateDoors() {
		short[] objects = this.objects[LAYER_GROUND];
		if (objects == null) {
			return;
		}

		short cell = cellsClosed ? (short) 33 : (short) 32;
		short purple = time >= 10 * 60 && time < 22 * 60 ? (short) 32 : (short) 36;

		int n = objects[0];
		for (int i = 0; i < n; ++i) {
			int idx = i << 2;
			int obj = objects[idx + 1];
			if (obj == Objects.DOOR_CELL) {
				objects[idx + 2] = (short) (cell | (objects[idx + 2] & 0xFF00));
				continue;
			}
			if (obj == Objects.DOOR_OUTSIDE) {
				objects[idx + 2] = (short) (purple | (objects[idx + 2] & 0xFF00));
				continue;
			}
			if (obj == Objects.DOOR_PRISON_ENTRANCE) {
				objects[idx + 2] = (short) ((entranceOpen ? (short) 32 : (short) 35) | (objects[idx + 2] & 0xFF00));
				continue;
			}
			// update serving tables on meal time
			if (obj == Objects.SERVING_TABLE) {
				if (routine != SC_BREAKFAST && routine != SC_EVENING_MEAL) {
					objects[idx + 2] = (short) (2 | (objects[idx + 2] & 0xFF00));
					continue;
				}
				if (time % 60 == 0 || prevRoutine == SC_LOCKDOWN) {
					objects[idx + 2] = (short) (7 | (objects[idx + 2] & 0xFF00));
				}
//				continue;
			}
		}
	}

	void updateDirt(int n) {
		int objIdx = dirt[n * 3 + 2];

		while (true) {
			int pos = nextDirtPos++;
			if (pos >= roamPositions[0]) {
				pos = nextDirtPos = 0;
			}
			int x = roamPositions[(pos << 1) + 1];
			int y = roamPositions[(pos << 1) + 2];

			if (isFloor(tiles[0][x + y * width]) == (objects[LAYER_GROUND][objIdx + 1] == Objects.OUTSIDE_DIRT)) {
				continue;
			}

			objects[LAYER_GROUND][objIdx + 3] = dirt[n * 3] = (short) x;
			objects[LAYER_GROUND][objIdx + 4] = dirt[n * 3 + 1] = (short) y;
			break;
		}
	}

	void addObject(int object, int sprite, int w, int h, int x, int y, int layer) {
		short[] objects = this.objects[layer];
		int idx = (objects[0]++) << 2;

		objects[idx + 1] = (short) object;
		objects[idx + 2] = (short) ((sprite) | ((w & 0x3) << 8) | ((h & 0x3) << 10));
		objects[idx + 3] = (short) x;
		objects[idx + 4] = (short) y;
	}

	int getObjectIdxAt(int x, int y, int layer) {
		short[] objects = this.objects[layer];
		if (objects != null) {
			int n = objects[0] << 2;
			for (int idx = 0; idx < n; idx += 4) {
				int ox = objects[idx + 3], oy = objects[idx + 4];
				short sprite = objects[idx + 2];
				int w = (sprite & (3 << 8)) >> 8, h = (sprite & (3 << 10)) >> 10;
				if ((x == ox && y == oy)
						// check dimensions of non-single tile objects
						|| (x >= ox && x < ox + w && y > oy - h && y <= oy)) {
					return idx;
				}
			}
		}
		return -1;
	}

	int findObject(int obj, int layer, int startIdx) {
		short[] objects = this.objects[layer];
		if (objects != null) {
			int n = objects[0] << 2;
			for (int idx = startIdx; idx < n; idx += 4) {
				if ((objects[idx + 1] & 0xFF) == obj) {
					return idx;
				}
			}
		}
		return -1;
	}

	int getSeatIndex(short[] positions, int x, int y) {
		int n = positions[0];
		for (int i = 0; i < n; ++i) {
			int idx = (i << 1) + 1;
			int pos = positions[idx];
			if ((pos & 0xFF) == x && (pos >> 8 & 0xFF) == y) {
				return idx;
			}
		}
		return -1;
	}

	// endregion Map objects

	// region Effects

	static final int MAP_EFFECTS_COUNT = 3;
	static final int HIT_MARKERS_COUNT = 10;
	static final int HIT_MARKER_TIME = TPS + 5;
	int[] effects = new int[4 * MAP_EFFECTS_COUNT]; // {[effect, timer, x, y], ...}
	int[] hitMarkers = new int[4 * HIT_MARKERS_COUNT]; // {[number, timer, x, y], ...}

	void addHitMarker(int number, int x, int y) {
		int[] hitMarkers = this.hitMarkers;
		for (int i = 0; i < HIT_MARKERS_COUNT; ++i) {
			if (hitMarkers[(i << 2) | 1] == 0) {
				hitMarkers[i << 2] = number;
				hitMarkers[(i << 2) | 1] = HIT_MARKER_TIME;
				hitMarkers[(i << 2) | 2] = x;
				hitMarkers[(i << 2) | 3] = y;
				return;
			}
		}
		hitMarkers[0] = number;
		hitMarkers[1] = HIT_MARKER_TIME;
		hitMarkers[2] = x;
		hitMarkers[3] = y;
	}

	// endregion Effects

	// region Containers

	int getContainer(int objIdx) {
		int[] containers = this.containers;
		if (containers == null) return - 1;
		int n = containers[0];
		int idx = 1;
		for (int i = 0; i < n; ++i) {
			if (containers[idx] == objIdx) {
				return idx;
			}
			idx += containers[idx + 2] + 3;
		}
		return -1;
	}

	int getContainerByOwner(int npcId) {
		int[] containers = this.containers;
		if (containers == null) return - 1;
		int n = containers[0];
		int idx = 1;
		for (int i = 0; i < n; ++i) {
			if (containers[idx + 1] == npcId) {
				return idx;
			}
			idx += containers[idx + 2] + 3;
		}
		return -1;
	}

	void openContainer(int objIdx) {
		int idx = getContainer(objIdx);
		if (idx == -1) return;
		toilet = containers[idx + 1] == -Objects.TOILET;
		lastSelectedInventory = selectedInventory;
		selectedInventory = -1;
		containerOpen = idx;
		selectedSlot = 0;
		Sound.playEffect(Sound.SFX_OPEN);
	}

	// from inventory to container
	void putItem(int idx, int slot) {
		if (slot == -1) return;
		int[] containers = this.containers;
		int slots = containers[idx + 2];
		int item = player.inventory[slot];
		if (item == Items.ITEM_NULL) return;

		for (int i = 0; i < slots; ++i) {
			if (containers[idx + 3 + i] == Items.ITEM_NULL) {
				containers[idx + 3 + i] = item;
				player.inventory[slot] = Items.ITEM_NULL;
				return;
			}
		}
		Sound.playEffect(Sound.SFX_LOSE);
	}

	// from container to inventory
	void takeItem(int idx, int slot) {
		if (slot == -1) return;

		int item = containers[idx + 3 + slot];
		if (player.addItem(item, true)) {
			containers[idx + 3 + slot] = Items.ITEM_NULL;
		}
	}

	boolean removeIllegalItems(int idx) {
		if (idx == 0) return false;

		boolean res = false;
		int slots = containers[idx + 2];
		for (int i = 0; i < slots; ++i) {
			int item = containers[idx + 3 + i];
			if (item != Items.ITEM_NULL && isIllegal(item & Items.ITEM_ID_MASK)) {
				containers[idx + 3 + i] = Items.ITEM_NULL;
				res = true;
			}
		}
		return res;
	}

	// endregion Container

	// region Solid

	// tiles

	static boolean isFloor(byte tile) {
		switch (tile) {
		// TODO
		case 1:
		case 2:
		case 3:
		case 5:
		case 9:
		case 13:
		case 69:
		case 88:
		case 92:
			return true;
		}
		return false;
	}

	static boolean isDiggable(byte tile) {
		return getTileCollision(tile) == COLL_NONE;
	}

	static byte getTileCollision(byte tile) {
		switch (tile) {
		case 4:
		case 6:
		case 7:
		case 8:
		case 10:
		case 11:
		case 12:
		case 14:
		case 15:
		case 16:
		case 18:
		case 19:
		case 20:
		case 21:
		case 22:
		case 25:
		case 26:
		case 27:
		case 28:
		case 29:
		case 30:
		case 31:
		case 32:
		case 33:
		case 36:
		case 37:
		case 38:
		case 40:
		case 41:
		case 42:
		case 43:
		case 45:
		case 46:
		case 47:
		case 49:
		case 50:
		case 51:
		case 52:
		case 53:
		case 55:
		case 56:
		case 57:
		case 60:
		case 61:
		case 62:
		case 64:
		case 65:
		case 66:
		case 68:
		case 85:
		case 89:
		case 93:
		case 96:
		case 97:
		case 99:
			return COLL_SOLID;
		case 23:
		case 34:
		case 77:
		case 81:
			return COLL_SOLID_TRANSPARENT;
		case 24:
//		case 94:
		// water
		case 54:
		case 58:
		case 79:
		case 83:
		case 87:
		case 90:
		case 91:
		case 95:
		case 100:
			return COLL_SOLID_NO_SHADOW;
		}
		return COLL_NONE;
	}

	// objects

	static byte getObjectCollision(int i) {
		// TODO
		switch (i) {
		case Objects.TOILET:
		case Objects.CHAIR:
		case Objects.CABINET:
		case Objects.OVEN:
		case Objects.BED:
		case Objects.SIDEWAYS_PRISONER_BED:
		case Objects.PLAYER_BED:
		case Objects.PLAYER_SIDEWAYS_BED:
		case Objects.SOLITARY_BED:
		case Objects.MEDICAL_BED:
		case Objects.PAYPHONE:
		case Objects.CABLE_TV:
		case Objects.WASHING_MACHINE:
		case Objects.STASH:
		case Objects.SINK:
		case Objects.GUARD_BED:
		case Objects.TRAINING_BOOKSHELF:
		case Objects.VISITATION_GUEST_SEAT:
		case Objects.VISITATION_PLAYER_SEAT:
		case Objects.JOB_MAILROOM_FILE:
		case Objects.JOB_METAL_TOOLS:
		case Objects.JOB_DELIVERIES_BLUE_BOX:
		case Objects.JOB_DELIVERIES_RED_BOX:
		case Objects.JOB_DELIVERIES_TRUCK:
		case Objects.JOB_BOOK_CHEST:
		case Objects.GENERATOR:
		case Objects.SUN_LOUNGER:
			return Game.COLL_SOLID_INTERACT;
		case Objects.JOB_SELECTION:
		case Objects.SECURITY_CAMERA:
			return Game.COLL_WALL_INTERACT;
		case Objects.FREEZER:
		case Objects.JOB_DIRTY_LAUNDRY:
		case Objects.JOB_CLEAN_LAUNDRY:
		case Objects.JOB_RAW_METAL:
		case Objects.JOB_PREPARED_METAL:
		case Objects.JOB_RAW_WOOD:
		case Objects.JOB_PREPARED_WOOD:
		case Objects.JOB_GARDENING_TOOLS:
		case Objects.JOB_CLEANING_SUPPLIES:
		case Objects.JOB_FABRIC_CHEST:
		case Objects.JOB_CLOTHING_STORAGE:
		case Objects.MEDICAL_SUPPLIES:
			return Game.COLL_CHEST;
		case Objects.VENT_SLATS:
		case Objects.DOOR_JUNGLE_ENTRANCE:
			return Game.COLL_SOLID;
		case Objects.DINING_TABLE:
		case Objects.SERVING_TABLE:
		case Objects.CUTLERY_TABLE:
		case Objects.TRAINING_INTERNET:
			return Game.COLL_TABLE;
		case Objects.DESK:
		case Objects.PLAYER_DESK:
			return Game.COLL_DESK;
		case Objects.TRAINING_TREADMILL:
		case Objects.TRAINING_WEIGHT:
			return Game.COLL_GYM;
		case Objects.DOOR_CELL:
		case Objects.DOOR_OUTSIDE:
			return Game.COLL_DOOR;
		case Objects.DOOR_UTILITY:
		case Objects.DOOR_STAFF:
		case Objects.DOOR_KITCHEN:
		case Objects.DOOR_LAUNDRY:
		case Objects.DOOR_JANITOR:
		case Objects.DOOR_METALSHOP:
		case Objects.DOOR_LIBRARIAN:
		case Objects.DOOR_WOODSHOP:
		case Objects.DOOR_PRISON_ENTRANCE:
		case Objects.DOOR_DELIVERIES:
		case Objects.DOOR_MAILROOM:
		case Objects.DOOR_GARDENING:
		case Objects.DOOR_TAILORSHOP:
		case Objects.DOOR_UTILITY_VENT:
			return Game.COLL_DOOR_STAFF;
		case Objects.SHOWER:
			return Game.COLL_SHOWER;
		case Objects.CONTRABAND_DETECTOR:
			return Game.COLL_DETECTOR;
		case Objects.VENT:
		case Objects.LADDER_UP:
		case Objects.LADDER_DOWN:
			return Game.COLL_NOT_SOLID_INTERACT;
		}
		return Game.COLL_NONE;
	}

	// endregion Solid

	// region Items

	static final int DESK1_BASE_COUNT = 32;
	static final int[] DESK1 = {
			DESK1_BASE_COUNT,
			Items.PACK_OF_MINTS,
			Items.LIGHTER,
			Items.WATCH,
			Items.BOTTLE_OF_MEDICINE,
			Items.SHAVING_CREAM,
			Items.MAGAZINE,
			Items.COMB,
			Items.PLASTIC_SPOON,
			Items.PLASTIC_KNIFE,
			Items.PLASTIC_FORK,
			Items.JAR_OF_INK,
			Items.TUB_OF_BLEACH,
			Items.TUBE_OF_TOOTHPASTE,
			Items.BAR_OF_CHOCOLATE,
			Items.ROLL_OF_TOILET_PAPER,
			Items.SOAP,
			Items.PACK_OF_PLAYING_CARDS,
			Items.BOOK,
			Items.TUBE_OF_SUPER_GLUE,
			Items.TUB_OF_TALCUM_POWDER,
			Items.DIRTY_INMATE_OUTFIT,
			Items.BATTERY,
			Items.SOCK,
			Items.PLUNGER,
			Items.CUP,
			Items.PAPER_CLIP,
			Items.RAZOR_BLADE,
			Items.TOOTHBRUSH,
			Items.WIRE,
			Items.DENTAL_FLOSS,
			Items.TV_REMOTE,
			Items.NAILS,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
	};

	static final int DESK2_BASE_COUNT = 13;
	static final int[] DESK2 = {
			DESK2_BASE_COUNT,
			Items.TIMBER,
			Items.ROLL_OF_DUCT_TAPE,
			Items.DIRT,
			Items.SPATULA,
			Items.FLASHLIGHT,
			Items.FILE,
			Items.COOKED_FOOD,
			Items.SHEET_OF_METAL,
			Items.FOIL,
			Items.COMB_SHIV,
			Items.CRAFTING_NOTE,
			Items.COMB_BLADE,
			Items.MEDIKIT,
			// jungle
			Items.RED_HERB,
	};

	static final int NPC_CARRY_BASE_COUNT = 35;
	static final int[] NPC_CARRY = {
			NPC_CARRY_BASE_COUNT,
			Items.PACK_OF_MINTS,
			Items.LIGHTER,
			Items.WATCH,
			Items.BOTTLE_OF_MEDICINE,
			Items.TIMBER,
			Items.ROLL_OF_DUCT_TAPE,
			Items.SHAVING_CREAM,
			Items.MAGAZINE,
			Items.BOTTLE_OF_SLEEPING_PILLS,
			Items.COMB,
			Items.GLASS_SHARD,
			Items.SPATULA,
			Items.BROOM,
			Items.MOP,
			Items.JAR_OF_INK,
			Items.TUB_OF_BLEACH,
			Items.TROWEL,
			Items.BAR_OF_CHOCOLATE,
			Items.ROLL_OF_TOILET_PAPER,
			Items.SOAP,
			Items.PACK_OF_PLAYING_CARDS,
			Items.BOOK,
			Items.TUBE_OF_SUPER_GLUE,
			Items.TUB_OF_TALCUM_POWDER,
			Items.FILE,
			Items.COOKED_FOOD,
			Items.BED_SHEET,
			Items.SOCK,
			Items.PLUNGER,
			Items.RAZOR_BLADE,
			Items.TOOTHBRUSH,
			Items.WIRE,
			Items.CRAFTING_NOTE,
			Items.DENTAL_FLOSS,
			Items.NAILS,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
			0,
	};

	static final int[] BUY = {
			Items.GUARD_OUTFIT, 50,
			Items.LIGHTER, 25,
			Items.WATCH, 25,
			Items.BOTTLE_OF_MEDICINE, 20,
			Items.TIMBER, 10,
			Items.ROLL_OF_DUCT_TAPE, 30,
			Items.SHAVING_CREAM, 25,
			Items.MAGAZINE, 15,
			Items.BOTTLE_OF_SLEEPING_PILLS, 25,
			Items.SCREWDRIVER, 75,
			Items.CROWBAR, 75,
			Items.BATON, 60,
			Items.HAMMER, 70,
			Items.JAR_OF_INK, 25,
			Items.LENGTH_OF_ROPE, 60,
			Items.BAR_OF_CHOCOLATE, 15,
			Items.TUBE_OF_SUPER_GLUE, 30,
			Items.TUB_OF_TALCUM_POWDER, 15,
//			Items.BALSA_WOOD, 50, // irongate
			Items.FLASHLIGHT, 30,
			Items.FILE, 50,
			Items.STEPLADDER, 60,
			Items.SHEET_OF_METAL, 25,
			Items.RAZOR_BLADE, 20,
			Items.WIRE, 25,
			Items.FOIL, 30,
			Items.CRAFTING_NOTE, 25,
			Items.MEDIKIT, 30,
//			Items.EXOTIC_FEATHER, 30, // jungle
//			Items.GREEN_HERB, 15,
//			Items.RED_HERB, 25,
			Items.NAILS, 40,
	};

	static final int[] CARRY_WEAPONS = {
			Items.PLASTIC_KNIFE,
			Items.PILLOW,
			Items.PLASTIC_FORK,
			Items.MOP,
			Items.COMB_SHIV,
			Items.COMB_BLADE,
			Items.TOOTHBRUSH_SHIV,
			Items.CROWBAR,
			Items.SOCK_MACE,
			Items.SUPER_SOCK_MACE,
			Items.WOODEN_BAT,
			Items.HAMMER,
//			Items.BATON,
			Items.GLASS_SHANK,
//			Items.KNUCKLE_DUSTER,
//			Items.SPIKED_BAT,
//			Items.NUNCHUKS,
//			Items.WHIP
	};

//	static int getItemDecay(int id) {
//		switch (id & Items.ITEM_ID_MASK) {
//		// TODO
//		}
//		return 0;
//	}

	static String getItemName(int id) {
		switch (id & Items.ITEM_ID_MASK) {
		case Items.CELL_KEY:
			return "Cell Key";
		case Items.STAFF_KEY:
			return "Staff Key";
		case Items.PACK_OF_MINTS:
			return "Pack of Mints";
		case Items.GUARD_OUTFIT:
			return "Guard Outfit";
		case Items.INMATE_OUTFIT:
			return "Inmate Outfit";
		case Items.STURDY_SHOVEL:
			return "Sturdy Shovel";
		case Items.ENTRANCE_KEY:
			return "Entrance Key";
		case Items.UTILITY_KEY:
			return "Utility Key";
		case Items.LIGHTER:
			return "Lighter";
		case Items.WATCH:
			return "Watch";
		case Items.BOTTLE_OF_MEDICINE:
			return "Bottle of Medicine";
		case Items.STUN_ROD:
			return "Stun Rod";
		case Items.TIMBER:
			return "Timber";
		case Items.ROLL_OF_DUCT_TAPE:
			return "Roll of Duct Tape";
		case Items.SHAVING_CREAM:
			return "Shaving Cream";
		case Items.MAGAZINE:
			return "Magazine";
		case Items.BOTTLE_OF_SLEEPING_PILLS:
			return "Bottle of Sleeping Pills";
		case Items.COMB:
			return "Comb";
		case Items.GLASS_SHARD:
			return "Glass Shard";
		case Items.GLASS_SHANK:
			return "Glass Shank";
		case Items.DEAD_RAT:
			return "Dead Rat";
		case Items.FIRE_EXTINGUISHER:
			return "Fire Extinguisher";
		case Items.RADIO_RECEIVER:
			return "Radio Receiver";
		case Items.PLASTIC_SPOON:
			return "Plastic Spoon";
		case Items.SCREWDRIVER:
			return "Screwdriver";
		case Items.CROWBAR:
			return "Crowbar";
		case Items.DIRT:
			return "Dirt";
		case Items.PLASTIC_KNIFE:
			return "Plastic Knife";
		case Items.PLASTIC_FORK:
			return "Plastic Fork";
		case Items.BATON:
			return "Baton";
		case Items.SPATULA:
			return "Spatula";
		case Items.HOE:
			return "Hoe";
		case Items.BROOM:
			return "Broom";
		case Items.SHEARS:
			return "Shears";
		case Items.HAMMER:
			return "Hammer";
		case Items.MOP:
			return "Mop";
		case Items.JAR_OF_INK:
			return "Jar of Ink";
		case Items.TUB_OF_BLEACH:
			return "Tub of Bleach";
		case Items.INFIRMARY_OVERALLS:
			return "Infirmary Overalls";
		case Items.STURDY_PICKAXE:
			return "Sturdy Pickaxe";
		case Items.TROWEL:
			return "Trowel";
		case Items.WALL_BLOCK:
			return "Wall Block";
		case Items.CONCRETE:
			return "Concrete";
		case Items.WORK_KEY:
			return "Work Key";
		case Items.LENGTH_OF_ROPE:
			return "Length of Rope";
		case Items.TUBE_OF_TOOTHPASTE:
			return "Tube of Toothpaste";
		case Items.BAR_OF_CHOCOLATE:
			return "Bar of Chocolate";
		case Items.ROLL_OF_TOILET_PAPER:
			return "Roll of Toilet Paper";
		case Items.SOAP:
			return "Soap";
		case Items.PACK_OF_PLAYING_CARDS:
			return "Pack of Playing Cards";
		case Items.BOOK:
			return "Book";
		case Items.TUBE_OF_SUPER_GLUE:
			return "Tube of Super Glue";
		case Items.TUB_OF_TALCUM_POWDER:
			return "Tub of Talcum Powder";
		case Items.WAD_OF_PUTTY:
			return "Wad of Putty";
		case Items.CANDLE:
			return "Candle";
		case Items.BALSA_WOOD:
			return "Balsa Wood";
		case Items.SAIL:
			return "Sail";
		case Items.PLASTIC_WORK_KEY:
			return "Plastic Work Key";
		case Items.WORK_KEY_MOLD:
			return "Work Key Mold";
		case Items.FLASHLIGHT:
			return "Flashlight";
		case Items.STURDY_CUTTERS:
			return "Strudy Cutters";
		case Items.FILE:
			return "File";
		case Items.DIRTY_GUARD_OUTFIT:
			return "Dirty Guard Outfit";
		case Items.DIRTY_INMATE_OUTFIT:
			return "Dirty Inmate Outfit";
		case Items.UNCOOKED_FOOD:
			return "Uncooked Food";
		case Items.COOKED_FOOD:
			return "Cooked Food";
		case Items.VENT_COVER:
			return "Vent Cover";
		case Items.STEPLADDER:
			return "Stepladder";
		case Items.BED_SHEET:
			return "Bed Sheet";
		case Items.WOODSHOP_KEY:
			return "Woodshop Key";
		case Items.STAFF_KEY_MOLD:
			return "Staff Key Mod";
		case Items.TIMBER_BRACE:
			return "Timber Brace";
		case Items.BATTERY:
			return "Battery";
		case Items.SOCK:
			return "Sock";
		case Items.UNVARNISHED_CHAIR:
			return "Unvarnished Chair";
		case Items.SHEET_OF_METAL:
			return "Sheet of Metal";
		case Items.LICENSE_PLATE:
			return "License Plate";
		case Items.METALSHOP_KEY:
			return "Metalshop Key";
		case Items.BAG_OF_CEMENT:
			return "Bag of Cement";
		case Items.PLUNGER:
			return "Plunger";
		case Items.SHEET_ROPE:
			return "Sheet Rope";
		case Items.UTILITY_KEY_MOLD:
			return "Utility Key Mold";
		case Items.CELL_KEY_MOLD:
			return "Cell Key Mold";
		case Items.MOLTEN_PLASTIC:
			return "Molten Plastic";
		case Items.PLASTIC_UTILITY_KEY:
			return "Plastic Utility Key";
		case Items.PLASTIC_STAFF_KEY:
			return "Plastic Staff Key";
		case Items.PLASTIC_CELL_KEY:
			return "Plastic Cell Key";
		case Items.PLASTIC_ENTRANCE_KEY:
			return "Plastic Entrance Key";
		case Items.ENTRANCE_KEY_MOLD:
			return "Entrance Key Mold";
		case Items.CUP:
			return "Cup";
		case Items.SMALL_SPEAKER:
			return "Small Speaker";
		case Items.CIRCUIT_BOARD:
			return "Circuit Board";
		case Items.PAPER_CLIP:
			return "Paper Clip";
		case Items.RAZOR_BLADE:
			return "Razor Blade";
		case Items.PILLOW:
			return "Pillow";
		case Items.TOOTHBRUSH:
			return "Toothbrush";
		case Items.TOOTHBRUSH_SHIV:
			return "Toothbrush Shiv";
		case Items.WIRE:
			return "Wire";
		case Items.POSTER:
			return "Poster";
		case Items.FOIL:
			return "Foil";
		case Items.PAPER_MACHE:
			return "Paper Mache";
		case Items.DIY_TATOO_KIT:
			return "DIY Tatoo Kit";
		case Items.SOCK_MACE:
			return "Sock Mace";
		case Items.SUPER_SOCK_MACE:
			return "Super Sock Mace";
		case Items.CUP_OF_MOLTEN_CHOCOLATE:
			return "Cup of Molten Chocolate";
		case Items.GAME_SET:
			return "Game Set";
		case Items.DIE:
			return "Die";
		case Items.NUNCHUKS:
			return "Nunchuks";
		case Items.COMB_SHIV:
			return "Comb Shiv";
		case Items.WHIP:
			return "Whip";
		case Items.KNUCKLE_DUSTER:
			return "Knuckle Duster";
		case Items.GRAPPLE_HEAD:
			return "Grapple Head";
		case Items.GRAPPLING_HOOK:
			return "Grappling Hook";
		case Items.LIGHTWEIGHT_SHOVEL:
			return "Lightweight Shovel";
		case Items.FLIMSY_SHOVEL:
			return "Flimsy Shovel";
		case Items.FAKE_WALL_BLOCK:
			return "Fake Wall Block";
		case Items.FAKE_VENT_COVER:
			return "Fake Vent Cover";
		case Items.FLIMSY_PICKAXE:
			return "Flimsy Pickaxe";
		case Items.LIGHTWEIGHT_PICKAXE:
			return "Lightweight Pickaxe";
		case Items.FLIMSY_CUTTERS:
			return "Flimsy Cutters";
		case Items.LIGHTWEIGHT_CUTTERS:
			return "Lightweight Cutters";
		case Items.TOOL_HANDLE:
			return "Tool Handle";
		case Items.CRAFTING_NOTE:
			return "Crafting Note";
		case Items.COMB_BLADE:
			return "Comb Blade";
		case Items.CONTRABAND_POUCH:
			return "Contraband Pouch";
		case Items.BED_DUMMY:
			return "Bed Dummy";
		case Items.POW_OUTFIT:
			return "POW Outfit";
		case Items.CUSHIONED_INMATE_OUTFIT:
			return "Cushioned Inmate Outfit";
		case Items.PADDED_INMATE_OUTFIT:
			return "Padded Inmate Outfit";
		case Items.PLATED_INMATE_OUTFIT:
			return "Plated Inmate Outfit";
		case Items.MEDIKIT:
			return "Medikit";
		case Items.HAT:
			return "Hat";
		case Items.VEST:
			return "Vest";
		case Items.UNDERPANTS:
			return "Underpants";
		case Items.SHORTS:
			return "Shorts";
		case Items.NEEDLE_THREAD:
			return "Needle & Thread";
		case Items.FABRIC:
			return "Fabric";
		case Items.PACKAGE_A:
			return "Package";
		case Items.PACKAGE_B:
			return "Package";
		case Items.PACKAGE_C:
			return "Package";
		case Items.LETTER:
			return "Letter";
		case Items.CUSHIONED_POW_OUTFIT:
			return "Cushioned POW Outfit";
		case Items.PADDED_POW_OUTFIT:
			return "Padded POW Outfit";
		case Items.PLATED_POW_OUTFIT:
			return "Plated POW Outfit";
		case Items.TV_REMOTE:
			return "TV Remove";
		case Items.SPONGE:
			return "Sponge";
		case Items.DVD:
			return "DVD";
		case Items.COOKIE:
			return "Cookie";
		case Items.MUFFIN:
			return "Muffin";
		case Items.EXOTIC_FEATHER:
			return "Exotic Feather";
		case Items.BANANAS:
			return "Bananas";
		case Items.UNSIGNED_ID_PAPERS:
			return "Unsigned ID Papers";
		case Items.ID_PAPERS:
			return "ID Papers";
		case Items.GREEN_HERB:
			return "Green Herb";
		case Items.RED_HERB:
			return "Red Herb";
		case Items.SILK_HANDKERCHIEF:
			return "Silk Handkerchief";
		case Items.DENTAL_FLOSS:
			return "Dental Floss";
		case Items.TEDDY_BEAR:
			return "Teddy Bear";
		case Items.HAND_CREAM:
			return "Hand Cream";
		case Items.POSTCARD:
			return "Postcard";
		case Items.PEDICURE_KIT:
			return "Pedicure Kit";
		case Items.HAND_FAN:
			return "Hand Fan";
		case Items.POCKET_WATCH:
			return "Pocket Watch";
		case Items.FAMILY_PHOTO:
			return "Family Photo";
		case Items.SERVICE_MEDAL:
			return "Service Medal";
		case Items.DOG_TAG:
			return "Dog Tag";
		case Items.VINES:
			return "Vines";
		case Items.COCONUT:
			return "Coconut";
		case Items.MANGO:
			return "Mango";
		case Items.RED_CHILI:
			return "Red Chili";
		case Items.SAND:
			return "Sand";
		case Items.SOMBRERO:
			return "Sombrero";
		case Items.FAKE_FENCE:
			return "Fake Fence";
		case Items.PONCHO:
			return "Poncho";
		case Items.UNCOOKED_BURRITO:
			return "Uncooked Burrito";
		case Items.BURRITO:
			return "Burrito";
		case Items.TRIBAL_DRUM:
			return "Tribal Drum";
		case Items.NAILS:
			return "Nails";
		case Items.STINGER_STRIP:
			return "Stinger Strip";
		case Items.MULTITOOL:
			return "Multitool";
		case Items.WOODEN_BAT:
			return "Wooden Bat";
		case Items.SPIKED_BAT:
			return "Spiked Bat";
		case Items.DURABLE_CONTRABAND_POUCH:
			return "Durable Contraband Pouch";
		case Items.CUTTING_FLOSS:
			return "Cutting Floss";
		case Items.POWERED_SCREWDRIVER:
			return "Powered Screwdriver";
		case Items.RAFT_BASE:
			return "Raft Base";
		case Items.MAKESHIFT_RAFT:
			return "Makeshift Raft";
		case Items.ZIPLINE_HOOK:
			return "Zipline Hook";
		case Items.DODO_DONUT:
			return "DoDo Donut";
		case Items.PENARIUM_BARREL:
			return "Penarium Barrel";
		}
		return null;
	}

	static boolean isIllegal(int id) {
		switch (id & Items.ITEM_ID_MASK) {
		case Items.CELL_KEY:
		case Items.STAFF_KEY:
		case Items.GUARD_OUTFIT:
		case Items.STURDY_SHOVEL:
		case Items.ENTRANCE_KEY:
		case Items.UTILITY_KEY:
		case Items.STUN_ROD:
		case Items.TIMBER:
		case Items.ROLL_OF_DUCT_TAPE:
		case Items.BOTTLE_OF_SLEEPING_PILLS:
		case Items.GLASS_SHARD:
		case Items.GLASS_SHANK:
		case Items.FIRE_EXTINGUISHER:
		case Items.RADIO_RECEIVER:
		case Items.SCREWDRIVER:
		case Items.CROWBAR:
		case Items.DIRT:
		case Items.BATON:
		case Items.SPATULA:
		case Items.SHEARS:
		case Items.HAMMER:
		case Items.INFIRMARY_OVERALLS:
		case Items.STURDY_PICKAXE:
		case Items.TROWEL:
		case Items.WALL_BLOCK:
		case Items.WORK_KEY:
		case Items.LENGTH_OF_ROPE:
		case Items.WAD_OF_PUTTY:
		case Items.BALSA_WOOD:
		case Items.SAIL:
		case Items.PLASTIC_WORK_KEY:
		case Items.WORK_KEY_MOLD:
		case Items.STURDY_CUTTERS:
		case Items.FILE:
		case Items.DIRTY_GUARD_OUTFIT:
		case Items.VENT_COVER:
		case Items.STEPLADDER:
		case Items.STAFF_KEY_MOLD:
		case Items.TIMBER_BRACE:
		case Items.SHEET_OF_METAL:
		case Items.LICENSE_PLATE:
		case Items.SHEET_ROPE:
		case Items.UTILITY_KEY_MOLD:
		case Items.CELL_KEY_MOLD:
		case Items.MOLTEN_PLASTIC:
		case Items.PLASTIC_UTILITY_KEY:
		case Items.PLASTIC_STAFF_KEY:
		case Items.PLASTIC_CELL_KEY:
		case Items.PLASTIC_ENTRANCE_KEY:
		case Items.ENTRANCE_KEY_MOLD:
		case Items.SMALL_SPEAKER:
		case Items.CIRCUIT_BOARD:
		case Items.TOOTHBRUSH_SHIV:
		case Items.FOIL:
		case Items.PAPER_MACHE:
		case Items.SOCK_MACE:
		case Items.SUPER_SOCK_MACE:
		case Items.CUP_OF_MOLTEN_CHOCOLATE:
		case Items.NUNCHUKS:
		case Items.COMB_SHIV:
		case Items.WHIP:
		case Items.KNUCKLE_DUSTER:
		case Items.GRAPPLE_HEAD:
		case Items.GRAPPLING_HOOK:
		case Items.LIGHTWEIGHT_SHOVEL:
		case Items.FLIMSY_SHOVEL:
		case Items.FAKE_WALL_BLOCK:
		case Items.FAKE_VENT_COVER:
		case Items.FLIMSY_PICKAXE:
		case Items.LIGHTWEIGHT_PICKAXE:
		case Items.FLIMSY_CUTTERS:
		case Items.LIGHTWEIGHT_CUTTERS:
		case Items.TOOL_HANDLE:
		case Items.CRAFTING_NOTE:
		case Items.COMB_BLADE:
		case Items.CONTRABAND_POUCH:
		case Items.BED_DUMMY:
		case Items.CUSHIONED_INMATE_OUTFIT:
		case Items.PADDED_INMATE_OUTFIT:
		case Items.PLATED_INMATE_OUTFIT:
		case Items.CUSHIONED_POW_OUTFIT:
		case Items.PADDED_POW_OUTFIT:
		case Items.PLATED_POW_OUTFIT:
		case Items.UNSIGNED_ID_PAPERS:
		case Items.ID_PAPERS:
		case Items.SAND:
		case Items.FAKE_FENCE:
		case Items.STINGER_STRIP:
		case Items.MULTITOOL:
		case Items.WOODEN_BAT:
		case Items.SPIKED_BAT:
		case Items.DURABLE_CONTRABAND_POUCH:
		case Items.CUTTING_FLOSS:
		case Items.POWERED_SCREWDRIVER:
		case Items.RAFT_BASE:
		case Items.MAKESHIFT_RAFT:
		case Items.ZIPLINE_HOOK:
			return true;
		}
		return false;
	}

	static int getItemAttack(int id) {
		switch (id & Items.ITEM_ID_MASK) {
		case Items.PLASTIC_KNIFE:
		case Items.PILLOW:
		case Items.PLASTIC_FORK:
			return 1;
		case Items.MOP:
		case Items.COMB_SHIV:
		case Items.COMB_BLADE:
		case Items.TOOTHBRUSH_SHIV:
			return 2;
		case Items.CROWBAR:
		case Items.SOCK_MACE:
		case Items.SUPER_SOCK_MACE:
		case Items.WOODEN_BAT:
		case Items.HAMMER:
		case Items.BATON:
			return 3;
		case Items.GLASS_SHANK:
		case Items.KNUCKLE_DUSTER:
		case Items.SPIKED_BAT:
			return 4;
		case Items.NUNCHUKS:
		case Items.WHIP:
			return 5;
//		case Items.SHOE_KNIFE:
//			return 3;
//		case Items.METAL_RIMMED_HAT:
//			return 4;
//		case Items.STUN_PEN:
//			return 3;
//		case Items.BASEBALL_BAT:
//			return 4;
		}
		return 0;
	}

	static int getItemHeal(int id) {
		switch (id & Items.ITEM_ID_MASK) {
		case Items.BOTTLE_OF_MEDICINE:
		case Items.GREEN_HERB:
			return 5;
		case Items.RED_HERB:
			return 10;
		case Items.MEDIKIT:
			return 15;
		default:
			return 0;
		}
	}

	static int getItemEnergy(int id) {
		switch (id & Items.ITEM_ID_MASK) {
		case Items.PACK_OF_MINTS:
			return 5;
		case Items.COOKED_FOOD:
		case Items.BANANAS:
		case Items.COCONUT:
		case Items.MANGO:
		case Items.BURRITO:
			return 10;
		case Items.BAR_OF_CHOCOLATE:
		case Items.COOKIE:
		case Items.MUFFIN:
			return 15;
		default:
			return 0;
		}
	}

	static boolean hasDurability(int id) {
		switch (id & Items.ITEM_ID_MASK) {
		// TODO
		case Items.STURDY_SHOVEL:
		case Items.SHAVING_CREAM:
		case Items.SCREWDRIVER:
		case Items.PLASTIC_KNIFE:
		case Items.PLASTIC_FORK:
		case Items.STURDY_PICKAXE:
		case Items.TROWEL:
		case Items.TUBE_OF_TOOTHPASTE:
		case Items.PLASTIC_WORK_KEY:
		case Items.STURDY_CUTTERS:
		case Items.FILE:
		case Items.PLASTIC_UTILITY_KEY:
		case Items.PLASTIC_STAFF_KEY:
		case Items.PLASTIC_CELL_KEY:
		case Items.PLASTIC_ENTRANCE_KEY:
		case Items.LIGHTWEIGHT_SHOVEL:
		case Items.FLIMSY_SHOVEL:
		case Items.FLIMSY_PICKAXE:
		case Items.LIGHTWEIGHT_PICKAXE:
		case Items.FLIMSY_CUTTERS:
		case Items.LIGHTWEIGHT_CUTTERS:
		case Items.MULTITOOL:
		case Items.PLASTIC_SPOON:
		case Items.POWERED_SCREWDRIVER:
		case Items.CROWBAR:
		case Items.CUTTING_FLOSS:
		case Items.CONTRABAND_POUCH:
		case Items.DURABLE_CONTRABAND_POUCH:
		case Items.GRAPPLING_HOOK:
		case Items.SHEET_ROPE:
		case Items.LENGTH_OF_ROPE:
			return true;
		default:
			return false;
		}
	}

	int craft() {
		int[] s = new int[] { -1, -1, -1 };
		int intellect = player.statIntellect;
		int items = 0;
		if (craftSlots[0] != Items.ITEM_NULL) {
			s[0] = craftSlots[0] & Items.ITEM_ID_MASK;
			items++;
		}
		if (craftSlots[1] != Items.ITEM_NULL) {
			int t = craftSlots[1] & Items.ITEM_ID_MASK;
			if (s[0] == -1) {
				s[0] = t;
			} else if (s[0] > t) {
				s[1] = s[0];
				s[0] = t;
			} else {
				s[1] = t;
			}
			items++;
		}

		if (craftSlots[2] != Items.ITEM_NULL) {
			int t = craftSlots[2] & Items.ITEM_ID_MASK;
			if (s[0] == -1) {
				s[0] = t;
			} else if (s[0] > t) {
				s[2] = s[1];
				s[1] = s[0];
				s[0] = t;
			} else if (s[1] == -1 || s[1] > t) {
				s[2] = s[1];
				s[1] = t;
			} else {
				s[2] = t;
			}
			items++;
		}

		if (items < 2) return -1;

		if (items == 3 && (s[0] & Items.ITEM_ID_MASK) == Items.FABRIC
				&& (s[1] & Items.ITEM_ID_MASK) == Items.FABRIC
				&& (s[2] & Items.ITEM_ID_MASK) == Items.FABRIC) {
			return Items.HAT + NPC.rng.nextInt(4);
		}

		int[] recipies = Game.recipies;
		int l = recipies.length;
		for (int i = 0; i < l; i += 5) {
			if (recipies[i + 1] == s[0] && recipies[i + 2] == s[1] && recipies[i + 3] == s[2]) {
				if (recipies[i + 4] > intellect) return -recipies[i + 4];
				return recipies[i];
			}
		}

		return -1;
	}

	static final int[] recipies = {
			Items.CELL_KEY_MOLD, Items.CELL_KEY, Items.WAD_OF_PUTTY, -1, 20,
			Items.STAFF_KEY_MOLD, Items.STAFF_KEY, Items.WAD_OF_PUTTY, -1, 50,
			Items.INFIRMARY_OVERALLS, Items.GUARD_OUTFIT, Items.TUB_OF_BLEACH, -1, 50,
			Items.INFIRMARY_OVERALLS, Items.INMATE_OUTFIT, Items.TUB_OF_BLEACH, -1, 50,
			Items.CUSHIONED_INMATE_OUTFIT, Items.INMATE_OUTFIT, Items.ROLL_OF_DUCT_TAPE, Items.PILLOW, 30,
			Items.PADDED_INMATE_OUTFIT, Items.INMATE_OUTFIT, Items.ROLL_OF_DUCT_TAPE, Items.BOOK, 60,
			Items.PLATED_INMATE_OUTFIT, Items.INMATE_OUTFIT, Items.ROLL_OF_DUCT_TAPE, Items.SHEET_OF_METAL, 80,
			Items.MULTITOOL, Items.STURDY_SHOVEL, Items.ROLL_OF_DUCT_TAPE, Items.STURDY_PICKAXE, 90,
			Items.ENTRANCE_KEY_MOLD, Items.ENTRANCE_KEY, Items.WAD_OF_PUTTY, -1, 30,
			Items.UTILITY_KEY_MOLD, Items.UTILITY_KEY, Items.WAD_OF_PUTTY, -1, 40,
			Items.CUP_OF_MOLTEN_CHOCOLATE, Items.LIGHTER, Items.BAR_OF_CHOCOLATE, Items.CUP, 40,
			Items.MOLTEN_PLASTIC, Items.LIGHTER, Items.COMB, -1, 30,
			Items.MOLTEN_PLASTIC, Items.LIGHTER, Items.TOOTHBRUSH, -1, 30,
			Items.TIMBER_BRACE, Items.TIMBER, Items.TIMBER, -1, 20,
			Items.UNVARNISHED_CHAIR, Items.TIMBER, Items.TIMBER, Items.TIMBER, 30,
			Items.NUNCHUKS, Items.TIMBER, Items.TIMBER, Items.WIRE, 70,
			Items.WOODEN_BAT, Items.TIMBER, Items.ROLL_OF_DUCT_TAPE, -1, 40,
			Items.STURDY_PICKAXE, Items.TIMBER, Items.ROLL_OF_DUCT_TAPE, Items.LIGHTWEIGHT_PICKAXE, 80,
			Items.LIGHTWEIGHT_PICKAXE, Items.TIMBER, Items.ROLL_OF_DUCT_TAPE, Items.FLIMSY_PICKAXE, 60,
			Items.SPIKED_BAT, Items.TIMBER, Items.ROLL_OF_DUCT_TAPE, Items.NAILS, 70,
			Items.TOOL_HANDLE, Items.TIMBER, Items.FILE, -1, 30,
			Items.SAIL, Items.TIMBER, Items.BED_SHEET, -1, 80,
			Items.WHIP, Items.TIMBER, Items.RAZOR_BLADE, Items.WIRE, 80,
			Items.ZIPLINE_HOOK, Items.TIMBER, Items.WIRE, -1, 60,
			Items.POSTER, Items.ROLL_OF_DUCT_TAPE, Items.MAGAZINE, -1, 20,
			Items.GLASS_SHANK, Items.ROLL_OF_DUCT_TAPE, Items.GLASS_SHARD, -1, 30,
			Items.GRAPPLE_HEAD, Items.ROLL_OF_DUCT_TAPE, Items.CROWBAR, Items.CROWBAR, 60,
			Items.FLIMSY_PICKAXE, Items.ROLL_OF_DUCT_TAPE, Items.CROWBAR, Items.TOOL_HANDLE, 40,
			Items.FLIMSY_CUTTERS, Items.ROLL_OF_DUCT_TAPE, Items.FILE, Items.FILE, 40,
			Items.LIGHTWEIGHT_CUTTERS, Items.ROLL_OF_DUCT_TAPE, Items.FILE, Items.FLIMSY_CUTTERS, 60,
			Items.STURDY_CUTTERS, Items.ROLL_OF_DUCT_TAPE, Items.FILE, Items.LIGHTWEIGHT_CUTTERS, 80,
			Items.STURDY_SHOVEL, Items.ROLL_OF_DUCT_TAPE, Items.SHEET_OF_METAL, Items.LIGHTWEIGHT_SHOVEL, 80,
			Items.LIGHTWEIGHT_SHOVEL, Items.ROLL_OF_DUCT_TAPE, Items.SHEET_OF_METAL, Items.FLIMSY_SHOVEL, 60,
			Items.FLIMSY_SHOVEL, Items.ROLL_OF_DUCT_TAPE, Items.SHEET_OF_METAL, Items.TOOL_HANDLE, 40,
			Items.KNUCKLE_DUSTER, Items.ROLL_OF_DUCT_TAPE, Items.RAZOR_BLADE, -1, 60,
			Items.CONTRABAND_POUCH, Items.ROLL_OF_DUCT_TAPE, Items.FOIL, -1, 50,
			Items.DURABLE_CONTRABAND_POUCH, Items.ROLL_OF_DUCT_TAPE, Items.FOIL, Items.FOIL, 70,
			Items.STINGER_STRIP, Items.ROLL_OF_DUCT_TAPE, Items.NAILS, Items.NAILS, 50,
			Items.COMB_BLADE, Items.COMB, Items.RAZOR_BLADE, -1, 20,
			Items.POWERED_SCREWDRIVER, Items.SCREWDRIVER, Items.BATTERY, Items.WIRE, 80,
			Items.GUARD_OUTFIT, Items.JAR_OF_INK, Items.INFIRMARY_OVERALLS, -1, 50,
			Items.FAKE_WALL_BLOCK, Items.JAR_OF_INK, Items.PAPER_MACHE, Items.PAPER_MACHE, 40,
			Items.ID_PAPERS, Items.JAR_OF_INK, Items.EXOTIC_FEATHER, Items.UNSIGNED_ID_PAPERS, 60,
			Items.WORK_KEY_MOLD, Items.WORK_KEY, Items.WAD_OF_PUTTY, -1, 50,
			Items.GRAPPLING_HOOK, Items.LENGTH_OF_ROPE, Items.GRAPPLE_HEAD, -1, 90,
			Items.RAFT_BASE, Items.LENGTH_OF_ROPE, Items.BALSA_WOOD, Items.BALSA_WOOD, 80,
			Items.MAKESHIFT_RAFT, Items.LENGTH_OF_ROPE, Items.SAIL, Items.RAFT_BASE, 80,
			Items.WAD_OF_PUTTY, Items.TUBE_OF_TOOTHPASTE, Items.TUB_OF_TALCUM_POWDER, -1, 20,
			Items.PAPER_MACHE, Items.ROLL_OF_TOILET_PAPER, Items.TUBE_OF_SUPER_GLUE, -1, 30,
			Items.SOCK_MACE, Items.SOAP, Items.SOCK, -1, 30,
			Items.PLASTIC_WORK_KEY, Items.WORK_KEY_MOLD, Items.MOLTEN_PLASTIC, -1, 70,
			Items.SHEET_ROPE, Items.BED_SHEET, Items.BED_SHEET, -1, 30,
			Items.BED_DUMMY, Items.BED_SHEET, Items.PILLOW, Items.PILLOW, 30,
			Items.PLASTIC_STAFF_KEY, Items.STAFF_KEY_MOLD, Items.MOLTEN_PLASTIC, -1, 80,
			Items.PLASTIC_UTILITY_KEY, Items.UTILITY_KEY_MOLD, Items.MOLTEN_PLASTIC, -1, 70,
			Items.PLASTIC_CELL_KEY, Items.CELL_KEY_MOLD, Items.MOLTEN_PLASTIC, -1, 50,
			Items.PLASTIC_ENTRANCE_KEY, Items.MOLTEN_PLASTIC, Items.ENTRANCE_KEY_MOLD, -1, 60,
			Items.CANDLE, Items.BATTERY, Items.WIRE, -1, 30,
			Items.SUPER_SOCK_MACE, Items.BATTERY, Items.SOCK, -1, 50,
			Items.FAKE_FENCE, Items.WIRE, Items.WIRE, Items.WIRE, 50,
			Items.FAKE_VENT_COVER, Items.PAPER_MACHE, Items.PAPER_MACHE, -1, 30,
			Items.CUTTING_FLOSS, Items.DENTAL_FLOSS, Items.DENTAL_FLOSS, Items.DENTAL_FLOSS, 40
	};

	// endregion Items

	// region NPC

	// not used yet
	void warnGuards(int x, int y) {
		NPC guard = null;
		int n = npcNum;
		for (int i = 1; i < n; ++i) {
			NPC npc = chars[i];
			if (!npc.guard || npc.aiState != NPC.AI_ROAM)
				continue;
			guard = npc;
		}

		if (guard == null) return;

		guard.aiState = NPC.AI_CHECK;
		guard.pathX = x;
		guard.pathY = y;
		guard.correctPath = false;
	}

	NPC pickRandomNPC(boolean guard, boolean notPlayer) {
		int n = npcNum;
		NPC res;

		do {
			res = chars[NPC.rng.nextInt(n)];
		} while (res == null || !(guard ? res.guard : res.inmate) || (notPlayer && !res.ai));

		return res;
	}

	String pickName() {
		String s;
		loop: while (true) {
			s = getName(NPC.rng.nextInt(TEXT_NAMES_COUNT));
			if (s == null)
				continue; // should not be reachable
			for (int i = 0; i < npcNum; ++i) {
				if (chars[i] != null && s.equals(chars[i].name))
					continue loop;
			}
			return s;
		}
	}

	static final int TEXT_NAMES_COUNT = 124;

	static String getName(int n) {
		switch (n) {
		case 0:
			return "Simon";
		case 1:
			return "Mike";
		case 2:
			return "Chris";
		case 3:
			return "Rich";
		case 4:
			return "Steve";
		case 5:
			return "Levi";
		case 6:
			return "Taylor";
		case 7:
			return "Martin";
		case 8:
			return "Gary";
		case 9:
			return "Shane";
		case 10:
			return "Darren";
		case 11:
			return "Adam";
		case 12:
			return "Lee";
		case 13:
			return "Craig";
		case 14:
			return "Matt";
		case 15:
			return "Stuart";
		case 16:
			return "Ricky";
		case 17:
			return "Trevor";
		case 18:
			return "Carl";
		case 19:
			return "Leeroy";
		case 20:
			return "Jared";
		case 21:
			return "Wayne";
		case 22:
			return "John";
		case 23:
			return "William";
		case 24:
			return "Edgar";
		case 25:
			return "Nick";
		case 26:
			return "Walder";
		case 27:
			return "Brad";
		case 28:
			return "Ross";
		case 29:
			return "Max";
		case 30:
			return "Paul";
		case 31:
			return "Hans";
		case 32:
			return "Clark";
		case 33:
			return "Hank";
		case 34:
			return "Walt";
		case 35:
			return "Pierre";
		case 36:
			return "Larcen";
		case 37:
			return "Ervin";
		case 38:
			return "Buster";
		case 39:
			return "Marcus";
		case 40:
			return "Whitney";
		case 41:
			return "Gregg";
		case 42:
			return "Chung";
		case 43:
			return "Rory";
		case 44:
			return "Marshall";
		case 45:
			return "Gil";
		case 46:
			return "Terrell";
		case 47:
			return "Odell";
		case 48:
			return "Samuel";
		case 49:
			return "Lance";
		case 50:
			return "Raphael";
		case 51:
			return "Sang";
		case 52:
			return "Shelby";
		case 53:
			return "Rolando";
		case 54:
			return "Micah";
		case 55:
			return "Ronald";
		case 56:
			return "Noah";
		case 57:
			return "Liam";
		case 58:
			return "Jacob";
		case 59:
			return "Mason";
		case 60:
			return "William";
		case 61:
			return "Ethan";
		case 62:
			return "Michael";
		case 63:
			return "Alexander";
		case 64:
			return "Jayden";
		case 65:
			return "Daniel";
		case 66:
			return "Elijah";
		case 67:
			return "Aiden";
		case 68:
			return "James";
		case 69:
			return "Benjamin";
		case 70:
			return "Matthew";
		case 71:
			return "Jackson";
		case 72:
			return "Logan";
		case 73:
			return "David";
		case 74:
			return "Anthony";
		case 75:
			return "Joseph";
		case 76:
			return "Joshua";
		case 77:
			return "Andrew";
		case 78:
			return "Lucas";
		case 79:
			return "Isaac";
		case 80:
			return "Caleb";
		case 81:
			return "Henry";
		case 82:
			return "Carter";
		case 83:
			return "Hunter";
		case 84:
			return "Owen";
		case 85:
			return "Sebastian";
		case 86:
			return "Isaiah";
		case 87:
			return "Wyatt";
		case 88:
			return "Gavin";
		case 89:
			return "Julian";
		case 90:
			return "Aaron";
		case 91:
			return "Cameron";
		case 92:
			return "Tobias";
		case 93:
			return "Chase";
		case 94:
			return "Bentley";
		case 95:
			return "Xavier";
		case 96:
			return "Mick";
		case 97:
			return "Cooper";
		case 98:
			return "Luis";
		case 99:
			return "Jessie";
		case 100:
			return "Bruce";
		case 101:
			return "Morales";
		case 102:
			return "Heiko";
		case 103:
			return "Irwingvh";
		case 104:
			return "Tasty";
		case 105:
			return "Rahool";
		case 106:
			return "Wolferine";
		case 107:
			return "Fraggdya";
		case 108:
			return "Boogie";
		case 109:
			return "Supercol";
		case 110:
			return "LeVeque";
		case 111:
			return "Keno";
		case 112:
			return "Blanks";
		case 113:
			return "Morris";
		case 114:
			return "Radford";
		case 115:
			return "MD";
		case 116:
			return "Mickknew";
		case 117:
			return "Spud";
		case 118:
			return "Steptoe";
		case 119:
			return "Rodney";
		case 120:
			return "Jevon";
		case 121:
			return "Jamal";
		case 122:
			return "Wesker";
		case 123:
			return "Redford";
		}
		return null;
	}

	static final int TEXT_CANTEEN = 0;
	static final int TEXT_GYM = 1;
	static final int TEXT_SHOWER = 2;
	static final int TEXT_LOCKDOWN = 3;
	static final int TEXT_ATTACKED = 4;
	static final int TEXT_REP_1 = 5;
	static final int TEXT_REP_2 = 6;
	static final int TEXT_REP_3 = 7;
	static final int TEXT_GUARD_TALK = 8;
	static final int TEXT_MED_STAFF = 9;
	static final int TEXT_JOB_STAFF = 10;

	static final int TEXT_CANTEEN_COUNT = 66;
	static final int TEXT_GYM_COUNT = 34;
	static final int TEXT_SHOWER_COUNT = 43;
	static final int TEXT_LOCKDOWN_COUNT = 31;
	static final int TEXT_ATTACKED_COUNT = 57;
	static final int TEXT_REP_1_COUNT = 38;
	static final int TEXT_REP_2_COUNT = 20;
	static final int TEXT_REP_3_COUNT = 16;
	static final int TEXT_GUARD_TALK_COUNT = 80;
	static final int TEXT_MED_STAFF_COUNT = 24;
	static final int TEXT_JOB_STAFF_COUNT = 31;

	static String getSpeechText(int type, int n) {
		n += 1;
		switch (type) {
		case TEXT_CANTEEN:
			switch (n) {
			case 1:
				return "You call this food?";
			case 2:
				return "There's a hair in my soup";
			case 3:
				return "Who threw that?";
			case 4:
				return "This is disgusting";
			case 5:
				return "Better hand over your pudding";
			case 6:
				return "Man im stuffed";
			case 7:
				return "Waiter!";
			case 8:
				return "Sick of this slop";
			case 9:
				return "Any seconds?";
			case 10:
				return "Tastes like soil";
			case 11:
				return "You gonna finish that?";
			case 12:
				return "Mind if i finish that?";
			case 13:
				return "I feel sick";
			case 14:
				return "This smells funny";
			case 15:
				return "This is rank";
			case 16:
				return "There's a fly in my mash";
			case 17:
				return "Try cooking it once in a while";
			case 18:
				return "You tried this?";
			case 19:
				return "Taste that";
			case 20:
				return "Eugh";
			case 21:
				return "I refuse to ingest this";
			case 22:
				return "I need my carbs";
			case 23:
				return "Guard! someone took my pudding!";
			case 24:
				return "My pudding is missing!";
			case 25:
				return "Yo i'm still hungry";
			case 26:
				return "Lap it up kid";
			case 27:
				return "Is this food?";
			case 28:
				return "I'll need a mint after this";
			case 29:
				return "Imagine having real food";
			case 30:
				return "Just pretend it's nice";
			case 31:
				return "It's not bad really";
			case 32:
				return "Bit overcooked";
			case 33:
				return "I've had better";
			case 34:
				return "Pass that salt";
			case 35:
				return "Could do with some seasoning";
			case 36:
				return "It's missing something";
			case 37:
				return "This resembles vomit";
			case 38:
				return "Who runs this kitchen?";
			case 39:
				return "The chef needs eliminating";
			case 40:
				return "+1 to the chef";
			case 41:
				return "Slow down";
			case 42:
				return "Don't talk with your gob full";
			case 43:
				return "Hand over the cake";
			case 44:
				return "Gimme that pudding";
			case 45:
				return "Call this a serving?";
			case 46:
				return "You planning on finishing that?";
			case 47:
				return "Shut the hell up fool";
			case 48:
				return "Do you mind?";
			case 49:
				return "Real food would be nice";
			case 50:
				return "Will y'all keep it down while I savour the flavor?";
			case 51:
				return "It's barely cooked";
			case 52:
				return "Reminds me of dog food";
			case 53:
				return "Smells rank";
			case 54:
				return "Honestly, smell that";
			case 55:
				return "That isn't a head hair..";
			case 56:
				return "Ditch the chef!";
			case 57:
				return "I vote this meal 10! ...out of 100";
			case 58:
				return "Awful this is";
			case 59:
				return "Your pudding or your soul, choose";
			case 60:
				return "Wouldn't mind the recipe";
			case 61:
				return "Waiter!";
			case 62:
				return "There's a meal in my fly!";
			case 63:
				return "Heck is this slop?";
			case 64:
				return "Code red!";
			case 65:
				return "Seat's taken boy";
			case 66:
				return "Only having three puddings 'cos i'm on a diet";
			}
			break;
		case TEXT_GYM:
			switch (n) {
			case 1:
				return "Working up a sweat";
			case 2:
				return "*gasp*";
			case 3:
				return "Need a drink";
			case 4:
				return "Check out these quads";
			case 5:
				return "Watch me flex";
			case 6:
				return "Working them abs";
			case 7:
				return "Let's get sweaty";
			case 8:
				return "What do you bench?";
			case 9:
				return "Push it";
			case 10:
				return "I'm pacing myself";
			case 11:
				return "Try and keep up";
			case 12:
				return "Crank it up";
			case 13:
				return "Hurry up pal";
			case 14:
				return "You done yet?";
			case 15:
				return "Gotta do my quads next";
			case 16:
				return "I'm not even tensing";
			case 17:
				return "Not even trying here";
			case 18:
				return "Nothing to it";
			case 19:
				return "I got this";
			case 20:
				return "Taking it easy";
			case 21:
				return "Started at the bottom";
			case 22:
				return "After im done on here I'ma clap you one";
			case 23:
				return "Pure muscle here";
			case 24:
				return "This is all me";
			case 25:
				return "Couldn't photoshop these abs if you tried";
			case 26:
				return "Staring at my abs? don't blame ya..";
			case 27:
				return "Training up to clip a guard";
			case 28:
				return "Getting hench over here";
			case 29:
				return "Ain't stopping till I'm hench!";
			case 30:
				return "*roar*";
			case 31:
				return "This is why no one messes with me";
			case 32:
				return "Seen these biceps?";
			case 33:
				return "I can even throw guards";
			case 34:
				return "Ever benchpressed a guard?";
			}
			break;
		case TEXT_SHOWER:
			switch (n) {
			case 1:
				return "I could be a friend to you";
			case 2:
				return "We could be friends";
			case 3:
				return "Pass the soap";
			case 4:
				return "Don't you be looking at my tools";
			case 5:
				return "You looking at?";
			case 6:
				return "Water's cold man!";
			case 7:
				return "You're invading my personal space";
			case 8:
				return "Oh I know you weren't just looking there";
			case 9:
				return "Keep your eyes north fool";
			case 10:
				return "Keep it down will ya";
			case 11:
				return "Hand over that soap";
			case 12:
				return "Who's got the soap?";
			case 13:
				return "Where the soap at?";
			case 14:
				return "Just lathering up";
			case 15:
				return "Budge up will ya";
			case 16:
				return "No shame here";
			case 17:
				return "Express yourself";
			case 18:
				return "It's too hot";
			case 19:
				return "Ouch my eyes!";
			case 20:
				return "Move";
			case 21:
				return "You cold or something?";
			case 22:
				return "Call me sometime";
			case 23:
				return "Any conditioner?";
			case 24:
				return "You guards enjoying the view?";
			case 25:
				return "This is the spot where i knocked some guys tooth out";
			case 26:
				return "I've made many friends in here";
			case 27:
				return "Well this is romantic";
			case 28:
				return "There's a perimeter 'round here";
			case 29:
				return "Oh do hush";
			case 30:
				return "Something wrong?";
			case 31:
				return "Seriously...";
			case 32:
				return "Drains clogged";
			case 33:
				return "My favorite place";
			case 34:
				return "Call yourself a man?";
			case 35:
				return "LOL!";
			case 36:
				return "I won't sleep tonight now";
			case 37:
				return "What's seen can't be unseen";
			case 38:
				return "What did your wife reckon to that?";
			case 39:
				return "Whats that rash you've got there, fella?";
			case 40:
				return "Hold me";
			case 41:
				return "Do you know that when you look at me it is a salvation?";
			case 42:
				return "I could drive on this road forever...";
			case 43:
				return "Would be happy with just one minute in your arms";
			}
			break;
		case TEXT_LOCKDOWN:
			switch (n) {
			case 1:
				return "How long's this gonna take?";
			case 2:
				return "Did someone escape?";
			case 3:
				return "Maybe someone escaped!";
			case 4:
				return "Sigh..";
			case 5:
				return "Not again!";
			case 6:
				return "What now?";
			case 7:
				return "Who's responsible for this?";
			case 8:
				return "Sort it out!";
			case 9:
				return "I demand my phone call";
			case 10:
				return "Someone flew the nest";
			case 11:
				return "Why should we be punished?";
			case 12:
				return "This is outrageous!";
			case 13:
				return "I'm taking this up with the union!";
			case 14:
				return "Wasting away in here!";
			case 15:
				return "Yawn..";
			case 16:
				return "Might as well just end it all";
			case 17:
				return "Boring..";
			case 18:
				return "I have places to be";
			case 19:
				return "Guards can't even count";
			case 20:
				return "Guards, learn to count!";
			case 21:
				return "He's probably long gone!";
			case 22:
				return "Who's playing hide and seek?";
			case 23:
				return "Let's speed this up";
			case 24:
				return "I'm late for my manicure!";
			case 25:
				return "Things to do, places to go, people to end";
			case 26:
				return "This is a violation of my rights!";
			case 27:
				return "Unshackle us!";
			case 28:
				return "Freeedommm!";
			case 29:
				return "Probably beyond the wall by now!";
			case 30:
				return "Who's the escapist?";
			case 31:
				return "Houdini strikes again!";
			}
			break;
		case TEXT_ATTACKED: {
			switch (n) {
			case 1:
				return "Help!";
			case 2:
				return "Huh?!";
			case 3:
				return "The heck!";
			case 4:
				return "OMD!";
			case 5:
				return "WTH!";
			case 6:
				return "Stop!";
			case 7:
				return "Dont!";
			case 8:
				return "No!";
			case 9:
				return "Right then..";
			case 10:
				return "It's on!";
			case 11:
				return "Bring it!";
			case 12:
				return "Here we go!";
			case 13:
				return "Why?";
			case 14:
				return "Why me?";
			case 15:
				return "Idiot";
			case 16:
				return "Time for a beat down";
			case 17:
				return "You're due a pasting";
			case 18:
				return "Time for a good hidin'";
			case 19:
				return "You're done";
			case 20:
				return "Wave goodbye to your teeth";
			case 21:
				return "Why you..";
			case 22:
				return "Alrighty then";
			case 23:
				return "Who the..";
			case 24:
				return "LOL!";
			case 25:
				return "Moron";
			case 26:
				return "You want some?";
			case 27:
				return "ORLY?";
			case 28:
				return "Bad move";
			case 29:
				return "Come on then!";
			case 30:
				return "Good times";
			case 31:
				return "Boom!";
			case 32:
				return "Here it comes";
			case 33:
				return "Comin' at ya!";
			case 34:
				return "Whats the meaning of this?";
			case 35:
				return "Haymaker comin' up";
			case 36:
				return "How rude";
			case 37:
				return "You muppet!";
			case 38:
				return "LMAO!";
			case 39:
				return "Wow";
			case 40:
				return "Easy boy";
			case 41:
				return "LOL!!!!";
			case 42:
				return "Hadoken!";
			case 43:
				return "Sonic boom!";
			case 44:
				return "Oi!";
			case 45:
				return "Let's settle this";
			case 46:
				return "Ouch";
			case 47:
				return "Why the ear man?";
			case 48:
				return "Bro?";
			case 49:
				return "Hear me out";
			case 50:
				return "Im under attack!";
			case 51:
				return "Requesting assistance!";
			case 52:
				return "Call the cops!";
			case 53:
				return "Dial 911!";
			case 54:
				return "Somebody help me!";
			case 55:
				return "Fool of a Took!";
			case 57:
				return "Please..";
			}
			break;
		}
		case TEXT_REP_1: {
			switch (n) {
			case 1:
				return "Get lost";
			case 2:
				return "Take a hike";
			case 3:
				return "Beat it kid";
			case 4:
				return "Got a problem?";
			case 5:
				return "You're pathetic";
			case 6:
				return "Got a problem?";
			case 7:
				return "Get out my face";
			case 8:
				return "Stop hassling me";
			case 9:
				return "Best watch yo' back";
			case 10:
				return "You startin' something?F";
			case 11:
				return "Keep on bothering me and I'll end you";
			case 12:
				return "I'll clip you";
			case 13:
				return "Keep walking fool";
			case 14:
				return "The hell you lookin' at?";
			case 15:
				return "You wanna end up in the infirmary?";
			case 16:
				return "Did I say you could speak?";
			case 17:
				return "Don't even think about opening your mouth";
			case 18:
				return "You speak when I say you can speak";
			case 19:
				return "Little man, begone";
			case 20:
				return "Make yourself scarce fool";
			case 21:
				return "You're a cretin";
			case 22:
				return "I should drop you right here";
			case 23:
				return "Kiss off";
			case 24:
				return "Scoot!";
			case 25:
				return "Don't you dare backchat me";
			case 26:
				return "Who do you think you are?";
			case 27:
				return "I'll close your mouth for you";
			case 28:
				return "Remove yourself fool";
			case 29:
				return "Go do yourself in";
			case 30:
				return "Moron";
			case 31:
				return "You're a weak little man";
			case 32:
				return "You're such a disease";
			case 33:
				return "You're nothing but a busta";
			case 34:
				return "Get lost punk";
			case 35:
				return "Shift";
			case 36:
				return "Keep on walking";
			case 37:
				return "Don't you eyeball me";
			case 38:
				return "You better not be eyeballing me";
			}
			break;
		}
		case TEXT_REP_2: {
			switch (n) {
			case 1:
				return "Did you need something?";
			case 2:
				return "What?";
			case 3:
				return "Yes?";
			case 4:
				return "I'm kinda busy";
			case 5:
				return "Sorry bro, not a good time";
			case 6:
				return "Ain't got time to chat";
			case 7:
				return "Later okay?";
			case 8:
				return "We'll catch up later";
			case 9:
				return "Yo?";
			case 10:
				return "Whaddup?";
			case 11:
				return "Not now";
			case 12:
				return "I can't help you";
			case 13:
				return "Hello";
			case 14:
				return "I just wanna get through the day okay?";
			case 15:
				return "I'm not here for convo";
			case 16:
				return "Let me just do my thing";
			case 17:
				return "Sorry pal I'm not here to make friends";
			case 18:
				return "I don't need friends";
			case 19:
				return "I'm preoccupied at the mo'";
			case 20:
				return "Cool story bro";
			}
			break;
		}
		case TEXT_REP_3: {
			switch (n) {
			case 1:
				return "Sup pal?";
			case 2:
				return "Alright bro'?";
			case 3:
				return "Hey how's it goin'?";
			case 4:
				return "Easy bro'";
			case 5:
				return "You good?";
			case 6:
				return "Respect bro'";
			case 7:
				return "I got your back";
			case 8:
				return "Need anything?";
			case 9:
				return "We cool bro'";
			case 10:
				return "Gimme a shout if you need somethin'";
			case 11:
				return "Hey man, you good?";
			case 12:
				return "We got each others backs yeah?";
			case 13:
				return "Got enough respect for you";
			case 14:
				return "You the man";
			case 15:
				return "Peace bro";
			case 16:
				return "I'm lookin' out for ya'";
			}
			break;
		}
		case TEXT_GUARD_TALK: {
			switch (n) {
			case 1:
				return "Do the crime, do the time";
			case 2:
				return "What?";
			case 3:
				return "I'm busy enjoying my freedom";
			case 4:
				return "If you're bored you can visit solitary";
			case 5:
				return "There's a place you can go";
			case 6:
				return "Heed my voice";
			case 7:
				return "My voice is law";
			case 8:
				return "I've places to be";
			case 9:
				return "I'm busy";
			case 10:
				return "Get on with it";
			case 11:
				return "Move along chap";
			case 12:
				return "You're delaying me";
			case 13:
				return "You're hindering me";
			case 14:
				return "I don't talk to strangers";
			case 15:
				return "Danger stranger!";
			case 16:
				return "I don't wish to hear it";
			case 17:
				return "I'm not interested really";
			case 18:
				return "Do I look like I'd be interested?";
			case 19:
				return "Sweep up this mess";
			case 20:
				return "Clean up this place";
			case 21:
				return "Polish them boots";
			case 22:
				return "Smarten up kid";
			case 23:
				return "At least sort your hair out";
			case 24:
				return "What, are we dating now?";
			case 25:
				return "Cleanup on aisle 4";
			case 26:
				return "Hush";
			case 27:
				return "Am I bothered?";
			case 28:
				return "I'm due a payrise";
			case 29:
				return "Payday's a'coming";
			case 30:
				return "I have people to batter";
			case 31:
				return "Busy enforcing rules";
			case 32:
				return "Did someone squeak?";
			case 33:
				return "What on earth do you want?";
			case 34:
				return "Couldn't be less interested";
			case 35:
				return "Give me 20 press ups";
			case 36:
				return "Make me a sandwich";
			case 37:
				return "Get the kettle on";
			case 38:
				return "Is that the kettle I hear?";
			case 39:
				return "Two sugars in mine...";
			case 40:
				return "Go fetch me a snack";
			case 41:
				return "Your mouth opens on my say so";
			case 42:
				return "I don't remember permitting you to speak";
			case 43:
				return "Last time your mouth opened it got slapped";
			case 44:
				return "I would be honored to end you";
			case 45:
				return "End of the line";
			case 46:
				return "My baton does the talking";
			case 47:
				return "I let my fists settle things";
			case 48:
				return "Keep on walkin'";
			case 49:
				return "One day I'll have a real job";
			case 50:
				return "Got any change?";
			case 51:
				return "Spare some change?";
			case 52:
				return "Back up";
			case 53:
				return "I set the pace";
			case 54:
				return "You have the right to nothing";
			case 55:
				return "You can be quite boring";
			case 56:
				return "You bore me";
			case 57:
				return "Honestly, take a bath";
			case 58:
				return "Your breath stinks pal";
			case 59:
				return "Smells like someone died";
			case 60:
				return "I've only battered nine people today";
			case 61:
				return "Solid I am y'know";
			case 62:
				return "Fear these guns";
			case 63:
				return "Go get your shinebox";
			case 64:
				return "Look sharp";
			case 65:
				return "Take a bow";
			case 66:
				return "Address me as your king";
			case 67:
				return "It's King for short";
			case 68:
				return "You can call me king";
			case 69:
				return "Worship me";
			case 70:
				return "I can't imagine many will miss you";
			case 71:
				return "I've been in contact with your wife";
			case 72:
				return "Your wife says hello";
			case 73:
				return "Taking your wife out to dinner";
			case 74:
				return "Got a lunch appointment with your wife";
			case 75:
				return "Your wife's told me all about you";
			case 76:
				return "Where would you like to land?";
			case 77:
				return "I don't go for the face";
			case 78:
				return "I'll snap you";
			case 79:
				return "I'll break you";
			case 80:
				return "Do you think you'll find a cure?";
			}
			break;
		}
		case TEXT_MED_STAFF: {
			switch (n) {
			case 1:
				return "Time is a healer";
			case 2:
				return "Are you in need of medical assistance?";
			case 3:
				return "Most wounds sustained in this prison are to the groinal area. FACT!";
			case 4:
				return "Adrenaline\nSaline solution\nall the same thing really isn't it?";
			case 5:
				return "Hmm, seem to have mixed up the blood test results again";
			case 6:
				return "Now, where did I leave that sample..";
			case 7:
				return "Good job we have plenty of penicilin in stock!";
			case 8:
				return "Nurse!";
			case 9:
				return "Sadly he didn't make it...";
			case 10:
				return "Your life is in our hands";
			case 11:
				return "Dont panic, I'm a doctor!";
			case 12:
				return "We're patient with patients";
			case 13:
				return "A spoonful of sugar makes the medicine go down";
			case 14:
				return "Our patient survival rate is over 30%!";
			case 15:
				return "Sadly our last patient flatlined, he never complained though";
			case 16:
				return "Those ragamuffins tried raiding this here medical container";
			case 17:
				return "No choice but to operate...";
			case 18:
				return "Of course we don't want to see our patients die, that's why we have curtains!";
			case 19:
				return "TLC will sort that out...";
			case 20:
				return "You call that a scar?";
			case 21:
				return "It's just a flesh wound";
			case 22:
				return "You'll survive";
			case 23:
				return "Was that orange juice in that glass or...";
			case 24:
				return "Doctor patient confidentiality? Never heard of it!";
			}
			break;
		}
		case TEXT_JOB_STAFF: {
			switch (n) {
			case 1:
				return "Do a job you can be proud of!";
			case 2:
				return "Competitive wages right here!";
			case 3:
				return "Always room for more workers";
			case 4:
				return "Don't be shy, step right up";
			case 5:
				return "Serve your sentence with pride, get employed";
			case 6:
				return "Prison industries always needs fresh workers";
			case 7:
				return "Think of how employment will look on your parole sheet!";
			case 8:
				return "A hard days work makes men of us all";
			case 9:
				return "Nothing better than an honest days work";
			case 10:
				return "Nothing beats an honest wage";
			case 11:
				return "You will find our jobs thoroughly engaging!";
			case 12:
				return "Motivation? Not important";
			case 13:
				return "Forge a career you can be proud of";
			case 14:
				return "Make your fellow prisoners green with envy- apply for a job today!";
			case 15:
				return "Background checks? Not needed";
			case 16:
				return "Amazing wage packets starting at $1 per day!";
			case 17:
				return "Be the talk of your prison- apply for a job today!";
			case 18:
				return "Plan for the future with our prison industries pension scheme!";
			case 19:
				return "Unmotivated? Useless? We need YOU!";
			case 20:
				return "Employment cleanses the soul";
			case 21:
				return "No one likes a dead beat";
			case 22:
				return "There's no such thing as a free lunch";
			case 23:
				return "Regain your honor- with a prison job!";
			case 24:
				return "Check the job board for new vacancies";
			case 25:
				return "Click on the job board to apply for a job";
			case 26:
				return "A working prisoner is a happy prisoner";
			case 27:
				return "The devil finds work for idle hands";
			case 28:
				return "Check back regular for new vacancies";
			case 29:
				return "Make your family proud- get a prison job!";
			case 30:
				return "No skills required";
			case 31:
				return "On the job training given";
			}
			break;
		}
		}
		// FIXME should not reach but it somehow does
		return "Error!";
	}

	static final int TEXT_BANTER_COUNT = 228;

	String getBanterText(int n) {
		n += 1;
		String guard = "Officer ".concat(pickRandomNPC(true, false).name);
		String inmate = pickRandomNPC(false, false).name;
		StringBuffer sb = Game.stringBuffer;
		sb.setLength(0);
		switch (n) {
		case 1:
			return "This place is a dump";
		case 2:
			return "This place is garbage";
		case 3:
			return "Oh you didn't know? Everyone in here's innocent";
		case 4:
			return "Innocent are ya? Same here";
		case 5:
			return "Oh you're innocent? Aren't we all";
		case 6:
			return "The guards are more crooked than the cons!";
		case 7:
			return "Trust no one";
		case 8:
			return "No one can be trusted";
		case 9:
			return "Someone took a dump in my sink";
		case 10:
			return "Someone took a dump on my bed";
		case 11:
			return "Parole meeting coming up, better keep my nose clean";
		case 12:
			return "I got rejected for early release";
		case 13:
			return "I gotta shank someone";
		case 14:
			return "I'm gonna find a little guy and start a fight";
		case 15:
			return "Don't look now but i think the screws are watching";
		case 16:
			return "I think i'm being watched";
		case 17:
			return "Is it me or is it warm in here?";
		case 18:
			return "Bit cold ain't it?";
		case 19:
			return "Chilly in here or what?";
		case 20:
			return "Freezing in here isn't it!";
		case 21:
			return "Boiling in here!";
		case 22:
			return "Has the aircon packed up again?";
		case 23:
			return "Nothing works in this place";
		case 24:
			return "I'm sure the screws are plotting something";
		case 25:
			return "A storm's brewing";
		case 26:
			return "Something big is gonna happen";
		case 27:
			return "I feel a change in the wind";
		case 28:
			return "Something big's going down";
		case 29:
			return "I used to be a butcher you know";
		case 30:
			return "I used to be a barber you know";
		case 31:
			return "I used to be a cab driver you know";
		case 32:
			return "I used to be a CEO you know";
		case 33:
			return "I used to be a builder you know";
		case 34:
			return "I used to own my own company you know";
		case 35:
			return "I used to run my own business you know";
		case 36:
			return "I used to be a game developer you know";
		case 37:
			return "I used to be homeless you know";
		case 38:
			return "I used to be a hitman you know";
		case 39:
			return "I used to be a con man you know";
		case 40:
			return "After that I opted for good times";
		case 41:
			return "So I switched gender";
		case 43:
			return "Ended up ending him in the end";
		case 44:
			return "He actually flew after that uppercut";
		case 45:
			return "Ended up in the gutter";
		case 46:
			return "Then I became a minion of the system";
		case 47:
			return "My lawyer played me bro";
		case 48:
			return "My lawyer was a double agent";
		case 49:
			return "Anything I did was in self defense";
		case 50:
			return "You played Spud's Quest? Brilliant game";
		case 51:
			return "Can't wait to break out";
		case 52:
			return "Just who does he think he is eh?";
		case 53:
			return "Who does he think he's talking to";
		case 54:
			return "Must be difficult being cross-eyed";
		case 55:
			return "Yawn";
		case 56:
			return "Sleepy...";
		case 57:
			return "Does my bum look big in this?";
		case 58:
			return "You smell nice";
		case 59:
			return "What is that smell?";
		case 60:
			return "Something stinks";
		case 61:
			return "Eugh smells like something died";
		case 62:
			return "I'm gonna be sick";
		case 63:
			return "I'm a victim of good times";
		case 64:
			return "I'm a victim of flexism";
		case 65:
			return "I'm a victim of heightism";
		case 66:
			return "See me flex";
		case 67:
			return "Been working out loads";
		case 68:
			return "I've been taking protein shakes";
		case 69:
			return "Been bulking up big time";
		case 70:
			return "You need biceps like these";
		case 71:
			return "Had to teach someone a lesson earlier";
		case 72:
			return "Had to batter someone earlier";
		case 73:
			return "Had to knock some sense into someone earlier";
		case 74:
			return "Had to remind someone of their position earlier";
		case 75:
			return "Had to chastise someone earlier";
		case 76:
			return "Had to punish someone earlier";
		case 77:
			return "He better not try it";
		case 78:
			return "I'd love to see him try me";
		case 79:
			return "He better watch his back";
		case 80:
			return "He's crusing for a bruising";
		case 81:
			return "I gotta go wing chun someone";
		case 82:
			return "I should go all bruce lee on them";
		case 83:
			return "He's testing my patience";
		case 84:
			return "My fist left a dent in his forehead";
		case 85:
			return "He spat out a tooth after i'd finished";
		case 86:
			return "They were in a heap on the floor after I'd done my thing";
		case 87:
			return "Tread lightly";
		case 88:
			return "I'm not in danger, I am the danger";
		case 89:
			return "Say my name";
		case 90:
			return "That was the day I split his wig";
		case 91:
			return "That day, when it rained...";
		case 92:
			return "Better call Paul!";
		case 93:
			return "That son of a gun crossed me";
		case 94:
			return "That son of a gun betrayed me";
		case 95:
			return "That son of a gun snitched on me";
		case 96:
			return "Can you hear that?";
		case 97:
			return "I've been working on my one inch punch";
		case 98:
			return "She said I was the father!";
		case 99:
			return "You gotta be kidding me right..";
		case 100:
			return "There were only eight of them so I had to take them out";
		case 101:
			return sb.append("I heard").append(guard).append("'s wife ran off with another guy").toString();
		case 102:
			return sb.append("I heard ").append(guard).append("'s wife left him").toString();
		case 103:
			return sb.append("Apparently ").append(guard).append("'s wife filed for divorce").toString();
		case 104:
			return sb.append("Apparently ").append(guard).append("'s wife passed away").toString();
		case 105:
			return sb.append("I heard ").append(guard).append("'s wife is pressing charges against him").toString();
		case 106:
			return sb.append("I heard ").append(guard).append("'s wife is sueing him").toString();
		case 107:
			return sb.append("I heard ").append(guard).append("'s wife ran off with another woman").toString();
		case 108:
			return sb.append("Apparently ").append(guard).append("'s dog died").toString();
		case 109:
			return sb.append("Apparently ").append(guard).append("'s dog got put down ").toString();
		case 110:
			return sb.append("I heard ").append(guard).append("'s cat died").toString();
		case 111:
			return sb.append("Apparently ").append(guard).append("'s cat got ran over").toString();
		case 112:
			return sb.append("I heard ").append(guard).append("'s cat attacked him").toString();
		case 113:
			return sb.append("Apparently ").append(guard).append("'s an alcoholic").toString();
		case 114:
			return sb.append(guard).append(" deleted one of my teeth bro!").toString();
		case 115:
			return sb.append(guard).append(" knocked my chin outta alignment!").toString();
		case 116:
			return sb.append(guard).append(" combed my hair with a brick!").toString();
		case 117:
			return sb.append("I heard ").append(guard).append("'s having therapy").toString();
		case 118:
			return sb.append("I heard ").append(guard).append("'s having marriage councelling").toString();
		case 119:
			return sb.append("Apparently ").append(guard).append("'s cheating on his mistress").toString();
		case 120:
			return sb.append("I heard ").append(guard).append("'s split with his wife").toString();
		case 121:
			return sb.append("Apparently ").append(guard).append("'s into men").toString();
		case 122:
			return sb.append("Looking forward to ").append(guard).append("'s getting fired").toString();
		case 123:
			return sb.append("I'm told ").append(guard).append("'s getting made redundant").toString();
		case 124:
			return sb.append("I heard ").append(guard).append("'s on the mobs hitlist").toString();
		case 125:
			return sb.append("Heard ").append(guard).append("'s in line for a beatdown").toString();
		case 126:
			return sb.append("I'm told ").append(guard).append("'s getting a beating tomorrow").toString();
		case 127:
			return sb.append("Spread word that ").append(guard).append(" had his wings clipped").toString();
		case 128:
			return sb.append("Apparently ").append(guard).append(" ended up on his back").toString();
		case 129:
			return sb.append("Apparently ").append(guard).append(" got robbed by an old geezer ").toString();
		case 130:
			return sb.append("Unfortunately ").append(inmate).append("'s up for release soon").toString();
		case 131:
			return sb.append("Apparently ").append(inmate).append("'s planning a breakout").toString();
		case 132:
			return sb.append("I heard ").append(inmate).append("'s wife passed away").toString();
		case 133:
			return sb.append("I'm told ").append(inmate).append("'s wife moved on").toString();
		case 134:
			return sb.append("I heard ").append(inmate).append("'s wife stopped writing").toString();
		case 135:
			return sb.append("I heard ").append(inmate).append("'s wife got took out").toString();
		case 136:
			return sb.append("I heard ").append(inmate).append("'s wife died").toString();
		case 137:
			return sb.append("I heard ").append(inmate).append("'s wife got arrested").toString();
		case 138:
			return sb.append("I heard ").append(inmate).append("'s in for a beating").toString();
		case 139:
			return sb.append("Apparently ").append(inmate).append("'s scheduled a seein' to").toString();
		case 140:
			return sb.append("Apparently ").append(inmate).append("'s in here for breaking and decorating").toString();
		case 141:
			return sb.append("Apparently ").append(inmate).append("'s in here for armed robbery").toString();
		case 142:
			return sb.append("I heard ").append(inmate).append("'s was framed").toString();
		case 143:
			return sb.append("I'm told ").append(inmate).append("'s in here for robbing yo' momma").toString();
		case 144:
			return sb.append("I'm told ").append(inmate).append(" is an undercover cop").toString();
		case 145:
			return sb.append("I heard ").append(inmate).append("'s an FBI informant").toString();
		case 146:
			return sb.append("I'm told ").append(inmate).append("'s a snitch").toString();
		case 147:
			return sb.append("I'm told ").append(inmate).append("'s a rat").toString();
		case 148:
			return sb.append("I'm told ").append(inmate).append("'s got some problem with me").toString();
		case 149:
			return sb.append("I heard ").append(inmate).append("'s after you").toString();
		case 150:
			return sb.append("I heard ").append(inmate).append("'s smuggling stuff").toString();
		case 151:
			return "Sometimes I laugh myself to sleep";
		case 152:
			return "A shotgun would be handy right now";
		case 153:
			return "Ended up eating my own shorts";
		case 154:
			return "Turns out my bro was my sis";
		case 155:
			return "I have nothing to declare but my innocence";
		case 156:
			return "They tore my cell to bits";
		case 157:
			return "Well they upturfed my entire cell";
		case 158:
			return "My toilet's broke again";
		case 159:
			return "Toilet's clogged up again man";
		case 160:
			return "So my wife stopped visiting when she heard that";
		case 161:
			return "So my wife stopped ringing when she heard that";
		case 162:
			return "The first rule of fight club is you do not talk about fight club";
		case 163:
			return "The screws in this place are mental";
		case 164:
			return "The guards in this place are a joke";
		case 165:
			return "The screws in this place are stupid";
		case 166:
			return "The guards in this place are nuts";
		case 167:
			return "You plotting an escape or what?";
		case 168:
			return "I hear there's an escape plot";
		case 169:
			return "If there was an escape plot I'd hope to be invited";
		case 170:
			return "Ever thought about escaping?";
		case 171:
			return "I predict a riot";
		case 172:
			return "I'm bored, wanna start a riot?";
		case 173:
			return "We should flood the gym";
		case 174:
			return "We should flood the canteen";
		case 175:
			return "We should flood the library";
		case 176:
			return "We should trash the canteen up";
		case 177:
			return "We should trash the gym up";
		case 178:
			return "We should trash the library";
		case 179:
			return "...That's what started me thinking";
		case 180:
			return "...That's what started me collecting stamps";
		case 181:
			return "...so I turned to crime";
		case 182:
			return "...so I spat some bars";
		case 183:
			return "I doubt that very much";
		case 184:
			return "I've always said that";
		case 185:
			return "I tend to agree";
		case 186:
			return "I just got out the SHU";
		case 187:
			return "The SHU is hell";
		case 188:
			return "The SHU can send you bonkers";
		case 189:
			return "So did you finish Spud's Quest or what?";
		case 190:
			return "Like I was saying...";
		case 191:
			return "Am I rambling?";
		case 192:
			return "Did I stutter?";
		case 193:
			return "Am I boring you?";
		case 194:
			return "They tried to jump me";
		case 195:
			return "I found a hair in my food";
		case 196:
			return "The dinners here taste like vomit";
		case 197:
			return "I could see it was about to turn ugly so I got outta there";
		case 198:
			return "*burp*";
		case 199:
			return "Been working on some new rumours";
		case 200:
			return "*hic*";
		case 201:
			return "He said what?";
		case 202:
			return "He's diggin' his own grave";
		case 203:
			return "You dropped one? ..or two?";
		case 204:
			return "Does he realize who i am?";
		case 205:
			return "Waiting on karma";
		case 206:
			return "Pretend you're having fun";
		case 207:
			return "Aint so bad";
		case 208:
			return "Adriaaaan!";
		case 209:
			return "Got a meeting in 10...";
		case 210:
			return "I often think I'm having too much fun";
		case 211:
			return "I downvoted this place online";
		case 212:
			return "You can never have too much fun";
		case 213:
			return "I'm having too much fun";
		case 214:
			return "Did someone squeak?";
		case 215:
			return "Hipsters..";
		case 216:
			return "I make the rules";
		case 217:
			return "I'm what counts out here";
		case 218:
			return "I took one for the team";
		case 219:
			return "I only fight small people";
		case 220:
			return "Wanna know how i got these scars?";
		case 221:
			return "Got battered with a spoon you know";
		case 222:
			return "So he came at me with a spoon";
		case 223:
			return "I had to fight off 10 men with just a spoon!";
		case 224:
			return "I'm here to amuse you?";
		case 225:
			return "Funny how?";
		case 226:
			return "I think he took his wallet!";
		case 227:
			return "I'm being trolled";
		case 228:
			return "What we have here is a failure to communicate";
		}
		return "Error!";
	}

	static final int TEXT_ROLLCALL_COMMENCE = 0;
	static final int TEXT_ROLLCALL_SHAKEDOWNS = 1;
	static final int TEXT_ROLLCALL_NAMES = 2;
	static final int TEXT_ROLLCALL_BANTER = 3;
	static final int TEXT_ROLLCALL_COMMENCE_COUNT = 19;
	static final int TEXT_ROLLCALL_COMMENCE_MINSEC_COUNT = 14;
	static final int TEXT_ROLLCALL_SHAKEDOWNS_COUNT = 5;
	static final int TEXT_ROLLCALL_BANTER_COUNT = 71;
	static final int TEXT_ROLLCALL_BANTER_MINSEC_COUNT = 41;

	static String getRollcallText(int stage, int n, boolean minsec) {
		n += 1;
		if (minsec) {
			switch (stage) {
			case TEXT_ROLLCALL_COMMENCE:
				switch (n) {
				case 1:
					return "Please line up";
				case 2:
					return "At ease folks";
				case 3:
					return "Howdy!";
				case 4:
					return "Sorry I'm late";
				case 5:
					return "Settle please";
				case 6:
					return "Quiet please";
				case 7:
					return "Now now chaps...";
				case 8:
					return "Right then";
				case 9:
					return "Alrighty then...";
				case 10:
					return "Count time";
				case 11:
					return "May I have your attention";
				case 12:
					return "Your attention please chaps";
				case 13:
					return "Lend me your ears";
				case 14:
					return "A fine body of men!";
				}
				break;
			case TEXT_ROLLCALL_SHAKEDOWNS:
				switch (n) {
				case 1:
					return "Those due a cell shakedown are as follows...";
				case 2:
					return "The lucky winners of todays shakedowns are...";
				case 3:
					return "The following are due a cell toss...";
				case 4:
					return "The lovelies about to get their cells searched are..";
				case 5:
					return "The following darlings have won a cell search...";
				}
				break;
			case TEXT_ROLLCALL_NAMES:
				break;
			case TEXT_ROLLCALL_BANTER:
				switch (n) {
				case 1:
					return "We're upgrading our cable TV package for all inmates";
				case 2:
					return "Todays meals will be relished with cavier";
				case 3:
					return "We aim to please";
				case 4:
					return "Our plans for a hot tub are looking good";
				case 5:
					return "The prisoner is always right";
				case 6:
					return "I'd like to commend you all";
				case 7:
					return "You've all made good progress";
				case 8:
					return "You're all due a pat on the back";
				case 9:
					return "Each pillow has been personally fluffed by us";
				case 10:
					return "Sadly we had to cancel next weeks excursion";
				case 11:
					return "The singer we booked for tonight had to cancel";
				case 12:
					return "We're at your service";
				case 13:
					return "We suspect an escapist among us";
				case 14:
					return "Any questions?";
				case 15:
					return "Why anyone would want to escape this place is beyond me!";
				case 16:
					return "Sadly our karaoke machine is knackered!";
				case 17:
					return "Some exciting news for you all";
				case 18:
					return "Some interesting developments";
				case 19:
					return "The warden may be visiting today";
				case 20:
					return "Someone dumped in the pond";
				case 21:
					return "Someone stole the wardens toupee";
				case 22:
					return "Someone broke into the storage shed";
				case 23:
					return "Someone devoured all the custard creams";
				case 24:
					return "Someone flooded the toilets";
				case 25:
					return "Someone flushed the wardens hat down the toilet";
				case 26:
					return "What's a rock hammer anyway?";
				case 27:
					return "We punish with love";
				case 28:
					return "Naughty boys will be sent to solitary";
				case 29:
					return "That reminds me...";
				case 30:
					return "Please behave today";
				case 31:
					return "Don't be afraid to ask for hugs";
				case 32:
					return "Your needs are of our utmost concern";
				case 33:
					return "Apparently someone escaped but soon returned";
				case 34:
					return "Most escapists return here by choice";
				case 35:
					return "In here, life is easy";
				case 36:
					return "You've never had it so good";
				case 37:
					return "I look around with pride";
				case 38:
					return "We've only gone and been given another award";
				case 39:
					return "And now for an important announcement...";
				case 40:
					return "Onto a more pressing issue...";
				case 41:
					return "Please keep off the grass";
				}
			}
			return "Error!";
		}
		switch (stage) {
		case TEXT_ROLLCALL_COMMENCE:
			switch (n) {
			case 1:
				return "Line up you maggots!";
			case 2:
				return "Settle down now!";
			case 3:
				return "Face forward you cretins!";
			case 4:
				return "Get in line morons!";
			case 5:
				return "Shut up and face me!";
			case 6:
				return "Stand to attention!";
			case 7:
				return "Face the front!";
			case 8:
				return "Shut your cakeholes!";
			case 9:
				return "Chop chop!";
			case 10:
				return "Let's do this";
			case 11:
				return "Shut it!";
			case 12:
				return "Look at the state of you all..";
			case 13:
				return "Time do you call this?";
			case 14:
				return "Salute me..";
			case 15:
				return "Settle ladies..";
			case 16:
				return "Oi!";
			case 17:
				return "Shut your mouths";
			case 18:
				return "Quiet!";
			case 19:
				return "Your king has arrived!";
			}
			break;
		case TEXT_ROLLCALL_SHAKEDOWNS:
			switch (n) {
			case 1:
				return "The maggots due a cell shakedown are as follows...";
			case 2:
				return "The lucky winners of todays shakedowns are...";
			case 3:
				return "The following scum are due a cell toss...";
			case 4:
				return "The cretins about to get their cells searched are..";
			case 5:
				return "The following morons have won a cell search...";
			}
			break;
		case TEXT_ROLLCALL_NAMES:
			break;
		case TEXT_ROLLCALL_BANTER:
			switch (n) {
			case 1:
				return "Just remember who's in charge here";
			case 2:
				return "The guards rule this place, not you cons";
			case 3:
				return "It's not a problem to dish out beatings";
			case 4:
				return "Any of you step out line you'll get clubbed";
			case 5:
				return "So just watch your backs y'hear?";
			case 6:
				return "Causing trouble is a shortcut to the infirmary";
			case 7:
				return "Don't even look at us unless we say so";
			case 8:
				return "When we say jump, you say 'how high?'";
			case 9:
				return "This is the way it is, get used to it";
			case 10:
				return "Frankly, we're sick of the lot of you";
			case 11:
				return "You eat when we tell you to eat";
			case 12:
				return "You sleep when we tell you to sleep";
			case 13:
				return "You all probably think you're smart";
			case 14:
				return "We will crush you like bugs";
			case 15:
				return "Keep out of mischief";
			case 16:
				return "Whoever trashed the canteen is in big trouble";
			case 17:
				return "Whoever flooded the gym will be destroyed";
			case 18:
				return "Whoever broke into the utility shed is finished";
			case 19:
				return "These boots were made for stomping";
			case 20:
				return "We have zero toleration for you maggots";
			case 21:
				return "Do you think prison is a joke?";
			case 22:
				return "I'll erase that look in your eyes";
			case 23:
				return "I just have to click my fingers and you're finished";
			case 24:
				return "I'll wipe that smirk off your faces";
			case 25:
				return "I am the judge and executioner here";
			case 26:
				return "I'm what counts out here";
			case 27:
				return "We've heard whispers of a breakout";
			case 28:
				return "The only thing breaking out around here is your teeth";
			case 29:
				return "We're paid well to keep you cretins in line";
			case 30:
				return "Some idiot was snooping around after lights out";
			case 31:
				return "One of you maggots raided the tool shed";
			case 32:
				return "Whoever sent death threats to the warden will be punished";
			case 33:
				return "Be a problem and i'll eject your teeth";
			case 34:
				return "Don't you be rolling your eyes at me";
			case 35:
				return "The last person who stepped out of line was flattened";
			case 36:
				return "Let me tell you cons how it is";
			case 37:
				return "Do we look stupid to you?";
			case 38:
				return "Put your hand up if you think we're stupid";
			case 39:
				return "Remember when you lot were important? Me neither";
			case 40:
				return "Someone's been smuggling spoons out the canteen";
			case 41:
				return "Someone's been tampering with the wardens chair";
			case 42:
				return "Someone's been tampering with the wardens hat";
			case 43:
				return "Who here thinks the rules don't apply to them?";
			case 44:
				return "Do you think you have rights or something?";
			case 45:
				return "You're all filth";
			case 46:
				return "We should put you all down";
			case 47:
				return "How many times do we have to repeat ourselves?";
			case 48:
				return "The rules are there to be followed";
			case 49:
				return "Someone's been tampering with the outer fence";
			case 50:
				return "One of you is due a good hidin'";
			case 51:
				return "Someone's been tampering with the wardens toupee";
			case 52:
				return "As my mother always used to say...";
			case 53:
				return "While we're on the subject...";
			case 54:
				return "Look at me when i'm shouting at you!";
			case 55:
				return "A streaking incident has been reported";
			case 56:
				return "That reminds me...";
			case 57:
				return "Which one of you is going to clean my shoe?";
			case 58:
				return "Someone pilfered the wardens underwear";
			case 59:
				return "As I used to say to my cheating ex...";
			case 60:
				return "I'll nod when you can speak";
			case 61:
				return "As my dear old nan used to say...";
			case 62:
				return "Pay attention";
			case 63:
				return "The canteen rations are being rationed";
			case 64:
				return "Have you washed behind your ears?";
			case 65:
				return "Mess about and you'll be eating soil";
			case 66:
				return "Never forget you're the dross of society";
			case 67:
				return "You have no friends";
			case 68:
				return "Your family have disowned you";
			case 69:
				return "Did I say you could cough?!";
			case 70:
				return "You will address me as your king";
			case 71:
				return "We suspect an escapist among us";
			}
		}
		return "Error!";
	}

	// endregion NPC text

	// region Textures

	static Image[] sprites = new Image[19];

	static Image tilesTexture;
	static Image itemsTexture;
	static Image objectsTexture;
	static Image groundTexture;
	static Image shadowsTexture;
	static Image hudSymbolsTexture;
	static Image markersTexture;

	static int[] intBuffer = new int[256];

	static int animationFrame;

	static void loadTextures() {
		try {
			itemsTexture = loadTiles("/items.png");
			objectsTexture = loadTiles("/objects.png");
			if (DRAW_SHADOWS) shadowsTexture = loadTiles("/shadow.png");
			if (DRAW_LIGHTS) {
				if (USE_M3G) {
					light3dTexture = (Image2D) Loader.load("/light.png")[0];
					underground3dTexture = (Image2D) Loader.load("/underground.png")[0];
				} else if (USE_MASCOT_CAPSULE) {
					lightMascotTexture = new com.mascotcapsule.micro3d.v3.Texture("/light.bmp", true);
					undergroundMascotTexture = new com.mascotcapsule.micro3d.v3.Texture("/underground.bmp", true);
				}
			}

			loadSpritesheet(Textures.INMATE4, "/inmate4.png");
			if (MORE_INMATES) {
				loadSpritesheet(Textures.INMATE1, "/inmate.png");
				loadSpritesheet(Textures.INMATE2, "/inmate2.png");
				loadSpritesheet(Textures.INMATE3, "/inmate3.png");
			} else {
				sprites[Textures.INMATE1] = sprites[Textures.INMATE4];
				sprites[Textures.INMATE2] = sprites[Textures.INMATE4];
				sprites[Textures.INMATE3] = sprites[Textures.INMATE4];
			}
			sprites[Textures.INMATE5] = sprites[Textures.INMATE4];
			sprites[Textures.INMATE6] = sprites[Textures.INMATE4];
			sprites[Textures.INMATE7] = sprites[Textures.INMATE4];
			sprites[Textures.INMATE8] = sprites[Textures.INMATE4];
			sprites[Textures.INMATE9] = sprites[Textures.INMATE4];
			sprites[Textures.INMATE10] = sprites[Textures.INMATE4];
			sprites[Textures.INMATE11] = sprites[Textures.INMATE4];
			loadSpritesheet(Textures.GUARD, "/guard.png");
			loadSpritesheet(Textures.SNIPER, "/sniper.png");
			loadSpritesheet(Textures.EMPLOYMENT_OFFICER, "/jobstaff.png");
			loadSpritesheet(Textures.DOCTOR, "/doctor.png");
			loadSpritesheet(Textures.WARDEN, "/warden.png");
			loadSpritesheet(Textures.OUTFIT_INMATE, "/outfit0.png");
			loadSpritesheet(Textures.OUTFIT_GUARD, "/outfit1.png");
			sprites[Textures.CHECKPOINT_GUARD] = objectsTexture;
			hudSymbolsTexture = loadTiles("/huds.png");
			markersTexture = loadTiles("/markers.png");
		} catch (Exception e) {
			if (LOGGING) {
				Profiler.log("loadTextures failed");
				Profiler.log(e.toString());
			}
			e.printStackTrace();
		}
	}

	// not used yet
	static void unloadMapTextures() {
		tilesTexture = null;
		groundTexture = null;
		System.gc();
	}

	private static Image loadTiles(String res) {
		try {
			return Image.createImage(res);
		} catch (Exception e) {
			if (LOGGING) {
				Profiler.log("load texture failed");
				Profiler.log(res);
				Profiler.log(e.toString());
			}
			e.printStackTrace();
		}
		return null;
	}

	private static void loadSpritesheet(int id, String res) {
		try {
			sprites[id] = Image.createImage(res);
		} catch (Exception e) {
			if (LOGGING) {
				Profiler.log("load sprite failed");
				Profiler.log(res);
				Profiler.log(e.toString());
			}
			e.printStackTrace();
		}
	}

// endregion Textures

	// region Font

	static int[] FONT_COLORS = new int[] {
			0xFFFFFFFF,
			0xFF000000,
			0xFFFF0000,
			0xFFC0C0C0,
			0xFFB4B4B4,
			0xFF7F7F7F,
			0xFF696969,
			0xFF232323,
			0xFFFF8000,
			0xFF7BA7FF,
			0xFF9BC4F3,
			0xFFFFFF00,
			0xFF003D80,
			0xFF00FF00,
			0xFFC00000,
			0xFF800000,
			0xFF0071AA,
			0xFF008000,
	};

	static int[] fontCharWidth;
	static int[] fontCharHeight;
	static int fontColor = FONT_COLOR_WHITE;
	private static int[][] fontWidths;
	private static byte[][][] fontData;

	private static int[][] fontCacheChars;
	private static Image[][] fontCacheImages;
	private static int[][][] fontCacheRgb;
	private static int[] fontCacheIdx;

	private static Image[][][] fontImages;

	// preallocated temp buffers
	static char[] charBuffer = new char[100];
	static StringBuffer stringBuffer = new StringBuffer();

	private static int splitResultWidth, splitResultCount; // output of getStringArray

	static void loadFonts() {
		fontCharWidth = new int[FONTS_COUNT];
		fontCharHeight = new int[FONTS_COUNT];
		fontWidths = new int[FONTS_COUNT][];
		fontData = new byte[FONTS_COUNT][][];
		if (USE_FONT_CACHE) {
			fontCacheChars = new int[FONT_CACHE_SIZE][];
			fontCacheIdx = new int[FONT_CACHE_SIZE];
			if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
				fontCacheRgb = new int[FONT_CACHE_SIZE][][];
			} else {
				fontCacheImages = new Image[FONT_CACHE_SIZE][];
			}
		} else {
			fontImages = new Image[FONTS_COUNT][][];
		}

		if (!loadFont(FONT_REGULAR, FONT_REGULAR_RES)) {
			throw new Error();
		}
		if (!loadFont(FONT_BOLD, FONT_BOLD_RES)) {
			loadFont(FONT_BOLD, FONT_REGULAR_RES);
		}
	}

	static boolean loadFont(int idx, String res) {
		try {
			DataInputStream d = new DataInputStream("".getClass().getResourceAsStream(res));
			try {
				// check magic header
				if (d.readInt() != 0xDE11CFAB) {
					return false;
				}
				// skip font name
				//noinspection ResultOfMethodCallIgnored
				d.skip(9);
				int charWidth = fontCharWidth[idx] = d.read();
				int charHeight = fontCharHeight[idx] = d.read();
				int cols = d.read();
				int rows = d.read();

				// reading char map is unnecessary since it's subset of ascii
//				Object j;
//				d.read((byte[])(j = new byte[d.readInt()]));
//				j = new String((byte[])j).toCharArray();

//				char[][] chars = new char[cols][rows];
//				int i = 0;
//				int x = 0;
//				int y = 0;
//				while (i < ((char[])j).length) {
//					char c = ((char[])j)[i];
//					if (c == '\n') {
//						y++;
//						x = 0;
//					} else if (c != '\r' && c != 0) {
//						chars[x++][y] = c;
//					}
//					i++;
//				}

				// so it's skipped
				//noinspection ResultOfMethodCallIgnored
				d.skip(d.readInt());

				int i;

				// read pixels
				int charsNum = cols * rows, charSize = charWidth * charHeight;
				byte[][] bitmap = fontData[idx] = new byte[charsNum][charSize];
				for (int c = 0; c < charsNum; ++c) {
					for (i = 0; i < charSize; ++i) {
						bitmap[c][i] = d.readByte();
					}
				}

				// read widths
				int[] widths = fontWidths[idx] = new int[charsNum];
				for (i = 0; i < charsNum; ++i) {
					widths[i] = d.readByte();
				}

				if (USE_FONT_CACHE) {
					fontCacheChars[idx] = new int[FONT_CACHE_SIZE];
					if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
						fontCacheRgb[idx] = new int[FONT_CACHE_SIZE][];
					} else {
						fontCacheImages[idx] = new Image[FONT_CACHE_SIZE];
					}
				} else {
					Image[][] fontImages = Game.fontImages[idx] = new Image[COUNT_FONT_COLORS][charsNum];
					int[] fontWidths = Game.fontWidths[idx];
					int[] rgb = Game.intBuffer;

					for (i = 0; i < COUNT_FONT_COLORS; ++i) {
						if (idx == FONT_BOLD
								&& i != FONT_COLOR_WHITE && i != FONT_COLOR_ORANGE && i != FONT_COLOR_RED_C0) {
							continue;
						}

						for (int j = 0; j < charsNum; ++j) {
							int c = j + '!';
							if (idx == FONT_BOLD
									&& (c < 'A' || c > 'Z') && c != '?') {
								continue;
							}

							byte[] charsData = bitmap[j];
							int color = FONT_COLORS[i];
							int w = fontWidths[j];
							int dest = 0;
							for (int cy = 0; cy < charHeight; ++cy) {
								int src = cy * charWidth;
								int end = src + w;

								while (src < end) {
									rgb[dest++] = charsData[src++] != 0 ? color : 0;
								}
							}
							// TODO make sheet instead and use drawRegion, too many image instances cause w810i to freeze a lot
							fontImages[i][j] = Image.createRGBImage(rgb, w, charHeight, true);
						}
					}
				}
			} finally {
				d.close();
			}
			return true;
		} catch (Exception e) {
			if (LOGGING) {
				Profiler.log("loadFont failed");
				Profiler.log(res);
				Profiler.log(e.toString());
			}
			e.printStackTrace();
		}
		return false;
	}

	static int textWidth(String text, int font) {
		int i = 0, x = 0;
		int l = text.length();
		int halfCharWidth = fontCharWidth[font] / 2;
		int[] fontWidths = Game.fontWidths[font];

		while (i < l) {
			int c = text.charAt(i++);
			if (c == ' ') {
				x += halfCharWidth;
				continue;
			}
			if (c < ' ' || c > '~') continue;
//			if (font == FONT_BOLD && (c >= 'a' && c <= 'z')) c -= ('a' - 'A');
			c -= '!';
			x += fontWidths[c] + 1;
		}
		return x;
	}

	static int charsWidth(char[] text, int len, int font) {
		int i = 0, x = 0;
		int halfCharWidth = fontCharWidth[font] / 2;
		int[] fontWidths = Game.fontWidths[font];

		while (i < len) {
			int c = text[i++];
			if (c == ' ') {
				x += halfCharWidth;
				continue;
			}
			if (c < ' ' || c > '~') continue;
//			if (font == FONT_BOLD && (c >= 'a' && c <= 'z')) c -= ('a' - 'A');
			c -= '!';
			x += fontWidths[c] + 1;
		}
		return x;
	}

	static int substringWidth(String text, int start, int end, int font) {
		int x = 0;
		int halfCharWidth = fontCharWidth[font] / 2;
		int[] fontWidths = Game.fontWidths[font];

		while (start < end) {
			int c = text.charAt(start++);
			if (c == ' ') {
				x += halfCharWidth;
				continue;
			}
			if (c < ' ' || c > '~') continue;
//			if (font == FONT_BOLD && (c >= 'a' && c <= 'z')) c -= ('a' - 'A');
			c -= '!';
			x += fontWidths[c] + 1;
		}
		return x;
	}

	static int drawText(Graphics g, String text, int x, int y, int font) {
		int l = text.length();
		if (l == 0) return x;

		int charWidth = fontCharWidth[font];
		int charHeight = fontCharHeight[font];
		int halfCharWidth = charWidth / 2;

		int fontColor = Game.fontColor;
		int color = FONT_COLORS[fontColor];

		int[] rgb = Game.intBuffer;

		int[] fontWidths = Game.fontWidths[font];
		byte[][] fontData = Game.fontData[font];

		int[] cacheChars = USE_FONT_CACHE ? fontCacheChars[font] : null;
		int[] fontCacheIdx = USE_FONT_CACHE ? Game.fontCacheIdx : null;
		Image[] fontCacheImages = !USE_FONT_CACHE || (USE_RGB_FONT_CACHE && !dontUseRgbFont) ? null : Game.fontCacheImages[font];
		int[][] fontCacheRgb = USE_FONT_CACHE && USE_RGB_FONT_CACHE && !dontUseRgbFont ? Game.fontCacheRgb[font] : null;
		Image[][] fontImages = USE_FONT_CACHE ? null : Game.fontImages[font];

		int i = 0;
		while (i < l) {
			// x = drawChar(g, chars[idx++], x, y, font);
			char c = text.charAt(i++);
			if (c == ' ') {
				x += halfCharWidth;
				continue;
			}
			if (c < ' ' || c > '~') continue;
//			if (font == FONT_BOLD && (c >= 'a' && c <= 'z')) c -= ('a' - 'A');
			c -= '!';

			int w = fontWidths[c];

			if (USE_FONT_CACHE) {
				Image img = null;
				img: {
					int id = c | (fontColor << 16);

					// try to get from cache
					for (int j = 0; j < FONT_CACHE_SIZE; ++j) {
						if (cacheChars[j] == id) {
							if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
								rgb = fontCacheRgb[j];
							} else {
								img = fontCacheImages[j];
							}
							break img;
						}
					}
					// not in cache, create image
					byte[] charsData = fontData[c];
					int dest = 0;
					int idx = fontCacheIdx[font];

					if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
						rgb = fontCacheRgb[idx];
						if (rgb == null) {
							fontCacheRgb[idx] = rgb = new int[charWidth * charHeight];
						}
					}

					for (int cy = 0; cy < charHeight; ++cy) {
						int src = cy * charWidth;
						int end = src + w;

						while (src < end) {
							rgb[dest++] = charsData[src++] != 0 ? color : 0;
						}
					}

					// put to cache
					if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
						fontCacheRgb[idx] = rgb;
					} else {
						fontCacheImages[idx] = img = Image.createRGBImage(rgb, /*charWidth*/ w, charHeight, true);
					}
					cacheChars[idx] = id;
					fontCacheIdx[font] = (idx + 1) % FONT_CACHE_SIZE;
				}

				if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
					g.drawRGB(rgb, 0, w, x, y, w, charHeight, true);
				} else {
					g.drawImage(img, x, y, 0);
				}
			} else {
				Image img = fontImages[fontColor][c];
				if (img == null) {
					// fallback
					img = fontImages[FONT_COLOR_WHITE][c];
				}
				g.drawImage(img, x, y, 0);
			}
			x += w + 1;
		}
		// return new x position
		return x;
	}

	// same as above
	static int drawText(Graphics g, char[] chars, int x, int y, int font) {
		int i = 0;

		int charWidth = fontCharWidth[font];
		int charHeight = fontCharHeight[font];
		int halfCharWidth = charWidth / 2;

		int fontColor = Game.fontColor;
		int color = FONT_COLORS[fontColor];

		int[] rgb = Game.intBuffer;

		int[] fontWidths = Game.fontWidths[font];
		byte[][] fontData = Game.fontData[font];

		int[] cacheChars = USE_FONT_CACHE ? fontCacheChars[font] : null;
		int[] fontCacheIdx = USE_FONT_CACHE ? Game.fontCacheIdx : null;
		Image[] fontCacheImages = !USE_FONT_CACHE || (USE_RGB_FONT_CACHE && !dontUseRgbFont) ? null : Game.fontCacheImages[font];
		int[][] fontCacheRgb = USE_FONT_CACHE && USE_RGB_FONT_CACHE && !dontUseRgbFont ? Game.fontCacheRgb[font] : null;
		Image[][] fontImages = USE_FONT_CACHE ? null : Game.fontImages[font];

		while (i < chars.length && chars[i] != 0) {
			// x = drawChar(g, chars[idx++], x, y, font);
			char c = chars[i++];
			if (c == ' ') {
				x += halfCharWidth;
				continue;
			}
			if (c < ' ' || c > '~') continue;
//			if (font == FONT_BOLD && (c >= 'a' && c <= 'z')) c -= ('a' - 'A');
			c -= '!';

			int w = fontWidths[c];

			if (USE_FONT_CACHE) {
				Image img = null;
				img: {
					int id = c | (fontColor << 16);

					// try to get from cache
					for (int j = 0; j < FONT_CACHE_SIZE; ++j) {
						if (cacheChars[j] == id) {
							if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
								rgb = fontCacheRgb[j];
							} else {
								img = fontCacheImages[j];
							}
							break img;
						}
					}
					// not in cache, create image
					byte[] charsData = fontData[c];
					int dest = 0;
					int idx = fontCacheIdx[font];

					if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
						rgb = fontCacheRgb[idx];
						if (rgb == null) {
							fontCacheRgb[idx] = rgb = new int[charWidth * charHeight];
						}
					}

					for (int cy = 0; cy < charHeight; ++cy) {
						int src = cy * charWidth;
						int end = src + w;

						while (src < end) {
							rgb[dest++] = charsData[src++] != 0 ? color : 0;
						}
					}

					// put to cache
					if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
						fontCacheRgb[idx] = rgb;
					} else {
						fontCacheImages[idx] = img = Image.createRGBImage(rgb, /*charWidth*/ w, charHeight, true);
					}
					cacheChars[idx] = id;
					fontCacheIdx[font] = (idx + 1) % FONT_CACHE_SIZE;
				}

				if (USE_RGB_FONT_CACHE && !dontUseRgbFont) {
					g.drawRGB(rgb, 0, w, x, y, w, charHeight, true);
				} else {
					g.drawImage(img, x, y, 0);
				}
			} else {
				Image img = fontImages[fontColor][c];
				if (img == null) {
					// fallback
					img = fontImages[FONT_COLOR_WHITE][c];
				}
				g.drawImage(img, x, y, 0);
			}
			x += w + 1;
		}
		// return new x position
		return x;
	}

	static int drawCenteredText(Graphics g, String text, int w, int y, int font) {
		return drawText(g, text, (w - textWidth(text, font)) >> 1, y, font);
	}

	static int drawNumber(Graphics g, int v, Image img, int sx, int sy, int cw, int ch, int dx, int dy) {
		char[] s = charBuffer;
		int n = intToCharBuffer(v, 0);
		for (int i = 0; i < n; i++) {
			g.drawRegion(img, sx + (s[i] - '0') * cw, sy, cw, ch, 0, dx, dy, 0);
			dx += cw;
		}
		return dx;
	}

	// only accepts positive numbers
	static int intToCharBuffer(int n, int i) {
		int start = i;
		char[] chars = charBuffer;
		if (n == 0) {
			chars[0] = '0';
			chars[1] = 0;
			return 1;
		}
		while (n != 0) {
			chars[i++] = (char) ((n % 10) + '0');
			n /= 10;
		}
		int k = i - 1;
		for (; start < k; ++start, --k) {
			char t = chars[start];
			chars[start] = chars[k];
			chars[k] = t;
		}
		chars[i] = 0;
		return i;
	}

	static void putDigitsToCharBuffer(int n, int i) {
		charBuffer[i] = (char) ('0' + (n >= 10 ? n / 10 : 0));
		charBuffer[i + 1] = (char) ('0' + (n % 10));
	}

	static String[] getStringArray(String[] out, String text, int maxWidth, int font) {
		out[0] = null;
		out[out.length - 1] = null;
		int count = 0;
		if (text == null || text.length() == 0 || text.equals(" ")) {
			splitResultWidth = 0;
			splitResultCount = 0;
			return out;
		}
		if (text.indexOf('\n') != -1) {
			int j = 0;
			int l = text.length();
			for (int i = 0; i < l; i++) {
				if (text.charAt(i) == '\n') {
					out = insert(out, count++, text.substring(j, i));
					j = i + 1;
				}
			}
			out = insert(out, count++, text.substring(j));
		} else {
			out = insert(out, count++, text);
		}
		int resWidth = 0;
		for (int i = 0; i < count; i++) {
			String s = (String) out[i];
			if (s == null) break;
			int tw = textWidth(s, font);
			if (tw >= maxWidth) {
				int i1 = 0;
				int l = s.length();
				a: for (int i2 = 0; i2 < l; i2++) {
					if (substringWidth(s, i1, i2+1, font) < maxWidth) continue;

					for (int j = i2; j > i1; j--) {
						char c = s.charAt(j);
						if (c == ' ' || (c >= ',' && c <= '/')) {
							String t = s.substring(i1, j + 1);
							tw = textWidth(t, font);
							if (tw > resWidth) resWidth = tw;
							out[i] = t;
							out = insert(out, i + 1, s.substring(j + 1));
							count++;
							i += 1;
							i2 = i1 = j + 1;
							continue a;
						}
					}
					i2 = i2 - 2;
					String t = s.substring(i1, i2);
					tw = textWidth(t, font);
					if (tw > resWidth) resWidth = tw;
					out[i] = t;
					out = insert(out, i + 1, s.substring(i2));
					count++;
					i2 = i1 = i2 + 1;
					i += 1;
				}
			} else if (tw > resWidth) {
				resWidth = tw;
			}
		}
		splitResultWidth = resWidth;
		splitResultCount = count;
		if (count != out.length) out[count] = null;
		return out;
	}

	private static String[] insert(String[] arr, int idx, String v) {
		if (arr[idx] != null) {
			if (arr[arr.length - 1] != null) {
				// full
				String[] newArr = new String[arr.length << 1];
				System.arraycopy(arr, 0, newArr, 0, arr.length);
				arr = newArr;
			}
			int size = arr.length - idx - 1;
			if (size > 0) System.arraycopy(arr, idx, arr, idx + 1, size);
		}
		arr[idx] = v;
		return arr;
	}

	// endregion

	// region Pathfinding

	static final int[] PATH_DIR_POSITIONS = new int[] {
			1, 0, // right
			0, -1, // up
			-1, 0, // left
			0, 1, // down
			1, -1, // right-up
			1, 1, // right-down
			-1, -1, // left-up
			-1, 1 // left-down
	};

	short[] nodeParent;
	short[] nodeG, nodeH;

	// linked list of open nodes
	short[] openNodePrev;
	short[] openNodeNext;
	int sortedNode;

	short[] visitedNodes;
	byte[] nodeDir, nodeX, nodeY;

	void allocatePathfind() {
		int size = width * height;

		nodeParent = new short[size];
		nodeG = new short[size];
		nodeH = new short[size];

		openNodePrev = new short[size];
		openNodeNext = new short[size];

		// TODO make old method accessible with preprocessor constant
		visitedNodes = new short[size];
		nodeDir = new byte[size];
		nodeX = new byte[size];
		nodeY = new byte[size];

		for (int i = 0; i < size; ++i) {
			nodeParent[i] = -1;
			openNodePrev[i] = -1;
			openNodeNext[i] = -1;
		}
	}

	boolean pathfind(int startX, int startY, int startDir, int targetX, int targetY, boolean noStaffDoors, short[] res) {
		int width = this.width;
		int height = this.height;

		short[] nodeParent = this.nodeParent;
		short[] nodeG = this.nodeG;
		short[] nodeH = this.nodeH;
		short[] openNodePrev = this.openNodePrev;
		short[] openNodeNext = this.openNodeNext;
		byte[] solid = this.solid[LAYER_GROUND]; // npc can only move on ground layer

		short[] visitedNodes = this.visitedNodes;
		byte[] nodeDir = this.nodeDir;
		byte[] nodeX = this.nodeX;
		byte[] nodeY = this.nodeY;

		int visited = 0;
		sortedNode = -1;

		int cur = startX + startY * width;
		visitedNodes[visited++] = (short) cur;

		int ny = cur / width;
		int nx = cur - ny * width;
		int g, h, dx, dy;
		int dir = startDir;

		while (cur != -1) {
			openRemove(cur);

			short gPrev = nodeG[cur];

			// close current node
			nodeG[cur] = -1;
			nodeH[cur] = -1;

			// finish
			if (nx == targetX && ny == targetY)
				break;

			for (int i = 0; i < 8; ++i) { // for each direction
				// new position
				int x = nx + PATH_DIR_POSITIONS[i << 1];
				int y = ny + PATH_DIR_POSITIONS[(i << 1) | 1];

				// oob check
				if (x < 0 || x >= width || y < 0 || y >= height)
					continue;

				if (i >= 4) { // check collision for both ways in diagonal dir
					if ((solid[nx + y * width] & COLL_BIT_SOLID_AI) != 0
							|| (solid[x + ny * width] & COLL_BIT_SOLID_AI) != 0)
						continue;
				}

				int n = x + y * width;
				byte s;

				// check if node is not closed and not solid
				if (nodeG[n] == -1 || ((s = solid[n]) & COLL_BIT_SOLID_AI) != 0)
					continue;
				if (noStaffDoors && s == COLL_DOOR_STAFF)
					continue;

				// add g cost
				g = gPrev + 10;
				// try to avoid objects
				if ((s & COLL_BIT_AVOID_AI) != 0) g += 15;
				// avoid diagonal move when unnecessary
				if (i >= 4) g += 4;
				// prefer keeping current facing
				if (i != dir) g += 4;
				if (i != startDir) g += 2;

				// check if node is not already open
				if (openNodePrev[n] == -1 && openNodeNext[n] == -1 && sortedNode != n) {
					// h cost is octile distance
					dx = (x - targetX);
					if (dx < 0) dx = -dx;
					dy = (y - targetY);
					if (dy < 0) dy = -dy;
					h = dx > dy ? (dx * 10 + dy * 5) : (dy * 10 + dx * 5);
//					h = dx*dx + dy*dy;

					nodeParent[n] = (short) cur;
					nodeG[n] = (short) g;
					nodeH[n] = (short) h;
					openAdd(n);

					visitedNodes[visited++] = (short) n;
					nodeDir[n] = (byte) i;
					nodeX[n] = (byte) x;
					nodeY[n] = (byte) y;
				} else if (nodeG[n] > g) { // or shorter
					nodeParent[n] = (short) cur;
					nodeG[n] = (short) g;

					// re-sort
					openRemove(n);
					openAdd(n);
				}
			}

			cur = sortedNode;
			if (cur == -1) break;
			dir = nodeDir[cur];
			nx = nodeX[cur];
			ny = nodeY[cur];
		}

		boolean ret = true;
		ret: {
			if (cur == -1) {
				// no path
				if (LOGGING) Profiler.log("NO PATH!");
				ret = false;
				break ret;
			}

			if (res == null) {
				// just check if path exists
				break ret;
			}

			// traceback
			int i = 1;
			while (cur != -1) {
				// oob check
				if (i >= res.length - 1) {
					ret = false;
					break ret;
				}

				int y = cur / width;
				res[i++] = (short) (cur - y * width);
				res[i++] = (short) y;
				cur = nodeParent[cur];
			}
			// set result length
			res[0] = (short) i;
		}

		// cleanup
		for (int i = 0; i < visited; ++i) {
			int n = visitedNodes[i] & 0xFFFF;
			nodeParent[n] = -1;
			nodeG[n] = 0;
			nodeH[n] = 0;

			openNodePrev[n] = -1;
			openNodeNext[n] = -1;
		}

		return ret;
	}

	// sorted linked list functions

	void openAdd(int n) {
		int i = sortedNode;
		if (i == -1) {
			// first node
			sortedNode = n;
			return;
		}

		short[] nodeG = this.nodeG;
		short[] nodeH = this.nodeH;
		short[] openNodePrev = this.openNodePrev;
		short[] openNodeNext = this.openNodeNext;

		int f = nodeG[n] + nodeH[n];
		int p = -1;
		while (i != -1 && f >= nodeG[i] + nodeH[i]) {
			p = i;
			i = openNodeNext[i];
		}

		if (p == -1) {
			sortedNode = n;
		} else {
			openNodeNext[p] = (short) n;
		}
		openNodePrev[n] = (short) p;
		openNodeNext[n] = (short) i;
		if (i != -1) openNodePrev[i] = (short) n;
	}

	void openRemove(int n) {
		if (openNodeNext[n] != -1) {
			openNodePrev[openNodeNext[n]] = openNodePrev[n];
		}

		if (sortedNode == n) {
			sortedNode = openNodeNext[n];
		} else if (openNodePrev[n] != -1) {
			openNodeNext[openNodePrev[n]] = openNodeNext[n];
		}

		openNodePrev[n] = -1;
		openNodeNext[n] = -1;
	}

	// endregion Pathfinding

	// region Math

	static final float PIO2 = (float) (Math.PI / 2f);

	public static float atan2(float y, float x) {
		float ax, ay, a, s, r;

		if (x == 0) {
			if (y > 0) return  PIO2;
			if (y < 0) return -PIO2;
			return 0;
		}

		ax = Math.abs(x);
		ay = Math.abs(y);

		a = (ax < ay) ? (ax / ay) : (ay / ax);
		s = a * a;
		r = ((-0.0464964749f * s + 0.15931422f) * s - 0.327622764f) * s * a + a;

		if (ay > ax) r = 1.57079637f - r;
		if (x < 0)   r = 3.14159274f - r;
		if (y < 0)   r = -r;
		return r;
	}

	// endregion Math
}

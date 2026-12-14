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
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Random;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.game.GameCanvas;
import javax.microedition.lcdui.game.Sprite;

/** @noinspection DataFlowIssue*/ // gives wrong warnings
class NPC implements Constants {
	
	static final int ANIM_REGULAR = 0; // walking
	static final int ANIM_PUNCH = 1; // punching
	static final int ANIM_FOOD = 2; // holding tray
	static final int ANIM_STUNNED = 3; // unconscious
	static final int ANIM_TIED = 4; // tied
	static final int ANIM_LYING = 5; // on bed
	static final int ANIM_WEIGHT = 6; // training weight
	
	static final int DIR_RIGHT = 0;
	static final int DIR_UP = 1;
	static final int DIR_LEFT = 2;
	static final int DIR_DOWN = 3;

	static final int AI_RESET = -1;
	static final int AI_IDLE = 0;
	static final int AI_CHECK = 1;
	static final int AI_ROAM = 2;
	static final int AI_ATTACK = 3;
	static final int AI_WAYPOINT = 4;
	static final int AI_SLEEP = 5;
	static final int AI_MEAL = 6;
	static final int AI_GYM = 7;
	static final int AI_WORK = 8;
	static final int AI_SHAKEDOWN = 9;

	static final int ACT_NONE = 0;
	static final int ACT_READING = 1;
	static final int ACT_CLEANING = 2;
	static final int ACT_SEARCHING = 3;
	static final int ACT_CHIPPING = 4;
	static final int ACT_DIGGING = 5;
	static final int ACT_CUTTING = 6;
	static final int ACT_UNSCREWING = 7;
	static final int ACT_CUTTING_VENT = 8;

	static Random rng = new Random();

	static int inmateRoamPos = rng.nextInt(10);
	static int guardRoamPos = rng.nextInt(10);
	static int rollcallPos = rng.nextInt(10);
	static int canteenServingPos;
	static int canteenSeatPos;
	static int showerPos = rng.nextInt(10);
	static int gymPos;

	private Sprite body;
	private Sprite outfit;
	
	Game map;
	int id;
	int typedId;
	boolean visible; // is visible on screen right now
	boolean hidden;
	
	int animation,
		direction;

	int bodyId,
		outfitId;

	int prevAnimation,
		prevDirection,
		prevOutfitId;
	
	int[] animationSequence;
	
	int x, y;
	int prevX, prevY;
	int layer = LAYER_GROUND;
	
	int state;
	int animationTimer;

	int animateToX = -1, animateToY = -1;
	
	// items
	int[] inventory = new int[6];
	int outfitItem, weapon;
	
	String name;
	
	// stats
	int statStrength = 30, statSpeed = 30, statIntellect = 30, statOpinion = 30;

	int health = 15;
	
	// ai
	int aiState = AI_RESET;
	NPC chaseTarget;
	boolean ai;
	boolean nextRoamPos = true;
	int aiWaitTimer = 0;
	int heatTimer = 0;
	int targetOffsetX, targetOffsetY;
	int bedX, bedY;
	boolean sitting;
	boolean training;
	int attackTimer;
	int wakeupTimer = -1;
	int angerTimer;
	int trainingFrame = 0;
	int aiWorkState; // or rollcall text for guards
	int animationFrame;
	int desk;
	boolean selling;
	boolean asking;
	int[] sell;
	boolean talked;

	int fighting;
	int stealing;

	// path
	int pathX, pathY;
	short[] path = new short[400];
	boolean correctPath;
	int pathStep;
	int pathEndDir = -1;
	boolean targetReached;
	float aiSpeed;
	
	String dialog;
	int dialogTimer, nextDialogTimer;
	String[] dialogRender = new String[3];
	boolean dialogNeedLayout = true;
	int dialogW, dialogH;

	boolean guard, inmate, other;

	boolean carried;
	
	// collision
	boolean canClimb, climb, climbed;
	boolean doorSound;
	boolean wasTryingToMove;
	int lastDoor;
	int lastShower;

	float xFloat = -1, yFloat = -1;

	boolean inShower;

	int job;
	int jobQuota;

	int gymObject;
	int gymObjectIdx = -1;

	NPC(Game map) {
		animationSequence = new int[5];
		prevAnimation = -1;
		this.map = map;
		this.ai = true;
	}
	
	void load(int bodyId, int outfitId) {
		this.bodyId = bodyId;
		this.outfitId = prevOutfitId = outfitId;
		guard = bodyId == Textures.GUARD;
		inmate = bodyId < Textures.GUARD;
		other = !guard && !inmate;
		for (int i = 0; i < 6; ++i) {
			inventory[i] = Items.ITEM_NULL;
		}
		outfitItem = (guard ? Items.GUARD_OUTFIT : Items.INMATE_OUTFIT) | Items.ITEM_DEFAULT_DURABILITY;
		weapon = Items.ITEM_NULL;

		if (bodyId == Textures.CHECKPOINT_GUARD) {
			direction = 109;
		}

		(this.body = new Sprite(Game.sprites[bodyId], 16, 16))
		.setRefPixelPosition(8, 8);

		if (outfitId != -1) {
			(this.outfit = new Sprite(Game.sprites[outfitId], 16, 16))
			.setRefPixelPosition(8, 8);
		}

		if (inmate && ai) {
			sell = new int[8];
		}
		aiSpeed = other ? OTHER_NPC_SPEED : NPC_SPEED;
	}
	
	void paint(Graphics g, int x, int y) {
		if (hidden || bodyId == Textures.SNIPER && (map.time < 6 * 60 || map.time >= 23 * 60))
			return;
		int frame = inmate && ai ? animationFrame : Game.animationFrame & 1;
		
		if (animation != prevAnimation || direction != prevDirection) {
			int[] animationSequence = this.animationSequence;
			switch (animation) {
			case ANIM_REGULAR:
			case ANIM_FOOD:
				int i;
				animationSequence[0] = i = animation * 8 + direction * 2;
				animationSequence[1] = i + 1;
				break;
			case ANIM_PUNCH:
				animationSequence[0] = animationSequence[1] = 8 + direction;
				break;
			case ANIM_STUNNED:
				animationSequence[0] = animationSequence[1] = 12;
				break;
			case ANIM_TIED:
				animationSequence[0] = 13;
				animationSequence[1] = 14;
				break;
			case ANIM_LYING:
				animationSequence[0] = animationSequence[1] = 15;
				break;
			case ANIM_WEIGHT:
				animationSequence[0] = 28;
				animationSequence[1] = 27;
				animationSequence[2] = 26;
				animationSequence[3] = 27;
				animationSequence[4] = 28;
				frame = ai ? trainingFrame >> 2 : (map.trainingTimer * 3 * 30) / (40 * TPS);
				break;
			default:
				animationSequence[0] = direction * 2;
				animationSequence[1] = direction * 2 + 1;
				break;
			}
			body.setFrameSequence(animationSequence);
			if (outfit != null) outfit.setFrameSequence(animationSequence);
			prevDirection = direction;
			prevAnimation = animation;
		}
		
		body.setPosition(x, y);
		body.setFrame(frame);
		body.paint(g);
		
		if (outfitId != -1 && !inShower) {
			Sprite outfit = this.outfit;
			if (outfit == null) {
				outfit = this.outfit = new Sprite(Game.sprites[outfitId], 16, 16);
				prevOutfitId = -1;
			}
			if (prevOutfitId != outfitId) {
				outfit.setImage(Game.sprites[outfitId], 16, 16);
				outfit.setFrameSequence(animationSequence);
				outfit.setRefPixelPosition(8, 8);
				prevOutfitId = outfitId;
			}
			
			outfit.setPosition(x, y);
			outfit.setFrame(frame);
			outfit.paint(g);
		}
		
		if (carry != null) {
			carry.paint(g, x, y - 8);
		} else if (!ai && map.carryingObject != -1) {
			short sprite = map.objects[layer][map.carryingObject + 2];
			int w = (sprite & (3 << 8)) >> 4, h = (sprite & (3 << 10)) >> 6;
			sprite &= 0xFF;
			g.drawRegion(Game.objectsTexture, ((sprite & 0xFF) % TILE_SIZE) * TILE_SIZE, (sprite / TILE_SIZE) * TILE_SIZE, w, h, 0, x, y - 8 - h + TILE_SIZE, 0);
		}
	}
	
	boolean isInZone(int zone) {
		if (!ai) {
			return map.inZones[zone];
		}
		return map.isInZone((int) x + 7, (int) y + 7, zone);
	}

	void tick() {
		if (animationTimer != 0 && --animationTimer == 0) {
			animation = state;
		}
		if (dialogTimer != 0 && --dialogTimer == 0) {
			dialog = null;
			dialogNeedLayout = true;
		}
		if (attackTimer != 0) {
			attackTimer--;
		}
		if (x != prevX || y != prevY) {
			// moved
			prevX = x;
			prevY = y;
			byte s1 = getCollision(0, 5, false);
			byte s2 = getCollision(15, 5, false);
			byte s3 = getCollision(0, 15, false);
			byte s4 = getCollision(15, 15, false);
			if (climbed
					&& s1 != COLL_TABLE && s1 != COLL_DESK && s1 != COLL_CHEST
					&& s2 != COLL_TABLE && s2 != COLL_DESK && s2 != COLL_CHEST
					&& s3 != COLL_TABLE && s3 != COLL_DESK && s3 != COLL_CHEST
					&& s4 != COLL_TABLE && s4 != COLL_DESK && s4 != COLL_CHEST){
				// got down from table
				climbed = false;
			} else if (climb && direction != NPC.DIR_DOWN) {
				// TODO
				yFloat = y -= 4;
				climb = false;
			}
			if (!ai) map.updateInteractFocus = true;

			if (s1 == COLL_DOOR || s2 == COLL_DOOR
					|| s3 == COLL_DOOR || s4 == COLL_DOOR
					|| s1 == COLL_DOOR_STAFF || s2 == COLL_DOOR_STAFF
					|| s3 == COLL_DOOR_STAFF || s4 == COLL_DOOR_STAFF) {
				// colliding with doors, play sound
				if (!doorSound && visible && (!ai || map.player.canSee(this))) {
					Sound.playEffect(Sound.SFX_DOOR);
				}
				doorSound = true;
			} else {
				doorSound = false;
				if (lastDoor != -1) {
					// uncheck hide flag
					map.objects[layer][lastDoor + 2] &= ~(1 << 12);
					lastDoor = -1;

					if (!ai && map.usedKeySlot != -1) {
						// reduce key durability
						reduceDurability(map.usedKeySlot);
						map.animateItem = map.usedKeySlot;
						map.usedKeySlot = -1;
					}
				}
			}

			if (inmate) {
				if (!(s1 == COLL_SHOWER || s2 == COLL_SHOWER
						|| s3 == COLL_SHOWER || s4 == COLL_SHOWER)) {
					// hide shower when not colliding
					if (lastShower != -1) {
						map.objects[layer][lastShower + 2] |= 1 << 12;
						lastShower = -1;
					}
				}

				// don't render outfit when in shower room
				inShower = (!ai || map.routine == SC_SHOWER_BLOCK) && isInZone(ZONE_SHOWER);

				if (layer == LAYER_ROOF &&
						s1 == COLL_NONE && s2 == COLL_NONE && s3 == COLL_NONE && s4 == COLL_NONE) {
					// fall from roof
					layer = LAYER_GROUND;
				}
			}
		}
		if (inmate) {
			if (animation == ANIM_FOOD &&
					((map.routine != SC_EVENING_MEAL && map.routine != SC_BREAKFAST)
							|| climbed || !isInZone(ZONE_CANTEEN))) {
				// remove tray when left from canteen
				animation = ANIM_REGULAR;
			}
			if (map.routine == SC_WORK_PERIOD && map.prevRoutine != SC_WORK_PERIOD) {
				jobQuota = 0;
			} else if (ai && map.prevRoutine == SC_WORK_PERIOD && map.routine != SC_WORK_PERIOD
					&& job != JOB_UNEMPLOYED && jobQuota < NPC_JOB_QUOTA_THRESHOLD) {
				map.jobs[job] = JOB_EXISTING_BIT | JOB_UNOCCUPIED;
				job = JOB_UNEMPLOYED;
			}
		}

		if (chaseTarget != null && health > 0) {
			// fight
			attack: {
				if (animationTimer != 0)
					break attack;

				int tx = chaseTarget.x, ty = chaseTarget.y;
				int dx = tx - x, dy = ty - y;
				if (!ai && (dx * dx + dy * dy > NPC_CHASE_LOSE_DISTANCE
						|| chaseTarget.health <= 0 || !chaseTarget.visible)) {
					chaseTarget = null;
					break attack;
				}
				if (dx * dx + dy * dy > TILE_SIZE * TILE_SIZE + 10)
					break attack;

				correctPath = false;
				if (ai) moveTowards(tx, ty, 0);
				if (attackTimer != 0)
					break attack;

				attackTimer = ((37 - (statSpeed / 5)) * TPS) / 30;
				if (!ai) {
					map.action = ACT_NONE;
					map.progress = 0;
					if (checkFatigued()) break attack;
					map.fatigue += 2;
					moveTowards(tx, ty, 0);
				}
				animation = ANIM_PUNCH;
				animationTimer = TPS >> 2;

				fighting = TPS >> 2;

				if (visible) {
					Sound.playEffect(NPC.rng.nextInt(2) == 0 ? Sound.SFX_ENHIT : SFX_HIT1);
				}

				int damage = statStrength / 14;

				if (weapon != Items.ITEM_NULL) {
					damage += Game.getItemAttack(weapon);
				}

				// defense
				switch (chaseTarget.outfitItem & Items.ITEM_ID_MASK) {
				case Items.GUARD_OUTFIT:
				case Items.CUSHIONED_INMATE_OUTFIT:
				case Items.CUSHIONED_POW_OUTFIT:
					damage -= 1;
				case Items.PADDED_INMATE_OUTFIT:
				case Items.PADDED_POW_OUTFIT:
					damage -= 2;
					break;
				case Items.PLATED_INMATE_OUTFIT:
				case Items.PLATED_POW_OUTFIT:
					damage -= 3;
					break;
				}

				chaseTarget.damage(this, damage);

				if (chaseTarget.health <= 0) {
					chaseTarget = null;
					if (ai) {
						aiState = AI_RESET;
						correctPath = false;
						aiWaitTimer = TPS;
						attackTimer = 0;
					}
				}
			}
		}

		if (animateToX != -1 && animateToY != -1) {
			// smooth move to position
			moveTowards(animateToX, animateToY, layer == LAYER_ROOF ? ROOF_ANIMATE_SPEED : ANIMATE_SPEED);
			if (animateToX == x && animateToY == y) {
				// animation done
				animateToX = -1;
				animateToY = -1;
				if (sitting || training) {
					direction = pathEndDir;
					if (!ai) {
						if (training && map.objects[LAYER_GROUND][gymObjectIdx + 1] == Objects.TRAINING_WEIGHT) {
							animation = ANIM_WEIGHT;
						}
						pathEndDir = -1;
					}
				}
				if (animatingInCabinet) {
					inCabinet = true;
					animatingInCabinet = false;
				}
			}
		}
	}

	void tickAI(int tick) {
		if (!ai) return;
		if (bodyId == Textures.SNIPER
				|| ((bodyId == Textures.EMPLOYMENT_OFFICER || bodyId == Textures.DOCTOR)
				&& targetReached)) {
			correctPath = false;
			if (tick % (TPS * 4) == 0) {
				direction = rng.nextInt(4);
			}
			if (bodyId == Textures.SNIPER) return;

			if ((x + 7) / TILE_SIZE == map.npcSpawnX && (y + 5) / TILE_SIZE == map.npcSpawnY) {
				hidden = true;
			} else if (dialogTimer == 0 && (nextDialogTimer == 0 || --nextDialogTimer == 0)) {
				if (rng.nextInt(20) != 0) {
					nextDialogTimer = TPS >> 1;
				} else {
					if (bodyId == Textures.DOCTOR) {
						dialog = Game.getSpeechText(Game.TEXT_MED_STAFF, rng.nextInt(Game.TEXT_MED_STAFF_COUNT));
					} else {
						dialog = Game.getSpeechText(Game.TEXT_JOB_STAFF, rng.nextInt(Game.TEXT_JOB_STAFF_COUNT));
					}
					dialogTimer = TPS * 2;
					nextDialogTimer = 5 * TPS;
					dialogNeedLayout = true;
				}
			}
		}
		if (bodyId == Textures.CHECKPOINT_GUARD) {
			if (!visible || map.checkpointOpen || (tick & 15) != 0) return;
			if (aiWaitTimer != 0 && --aiWaitTimer != 0)
				return;

			int dx = map.player.x - x, dy = map.player.y - y;
			int dist = dx * dx + dy * dy;
			if (dist < NPC_VIEW_DISTANCE) {
				dialog = "Papers please!";
				dialogTimer = TPS * 2;
				aiWaitTimer = 10;
			}

			return;
		}

		if (inmate && ((tick + typedId) % ANIMATION_TICKS) == 0 && ++animationFrame > 1)
			animationFrame = 0;

		if (fighting != 0) --fighting;
		if (health <= 0) {
			// stunned
			health = 0;
			if (wakeupTimer == -1) {
				if (guard) {
					map.guardsDown++;
					if (map.guardsDown >= (map.guards * 2) / 5 && !map.lockdown) {
						map.startLockdown();
					}
				} else if (inmate) {
					map.inmatesDown++;
				}
				int x = (this.x + 7) / TILE_SIZE;
				int y = (this.y + 7) / TILE_SIZE;
				if (map.solid[LAYER_GROUND][x + y * map.width] != COLL_NONE) {
					for (int n = 0; n < 4; ++n) {
						int ox = Game.PATH_DIR_POSITIONS[(3 - n) << 1];
						int oy = Game.PATH_DIR_POSITIONS[((3 - n) << 1) + 1];
						if (map.solid[LAYER_GROUND][x + ox + (y + oy) * map.width] == COLL_NONE) {
							x += ox;
							y += oy;
							break;
						}
					}
				}
				xFloat = this.x = x * TILE_SIZE;
				yFloat = this.y = y * TILE_SIZE;
				wakeupTimer = TPS * 20;
				angerTimer = TPS * 10 + rng.nextInt(TPS * 50);
			} else if (layer == LAYER_GROUND && animation != ANIM_TIED) {
				if (--wakeupTimer == 0) {
					if (guard) {
						map.guardsDown--;

						if (typedId < 5) {
							boolean hasKey = false;
							loop: for (int i = 0; i < 6; ++i) {
								if (i == Items.ITEM_NULL) continue;
								switch (inventory[i] & Items.ITEM_ID_MASK) {
								case Items.CELL_KEY:
								case Items.STAFF_KEY:
								case Items.ENTRANCE_KEY:
								case Items.UTILITY_KEY:
								case Items.WORK_KEY:
									hasKey = true;
									break loop;
								}
							}
							if (!hasKey) {
								map.note = NOTE_SOLITARY;
								map.solitaryReason = REASON_KEY;
							}
						}
					} else if (inmate) {
						map.inmatesDown--;
					}
					wakeupTimer = -1;
					animation = ANIM_REGULAR;
					chaseTarget = null;
					aiState = AI_RESET;
					aiWaitTimer = TPS;
					health = statStrength >> 1;
					carried = false;
					if (map.player.carry == this) {
						map.player.carry = null;
					}
					return;
				}
				animation = ANIM_STUNNED;
			}
			return;
		}
		if (layer != LAYER_GROUND || carried) {
			// can't move
			animation = ANIM_TIED;
			return;
		}

		if (angerTimer != 0) {
			angerTimer--;
		}
		if (animationTimer != 0) {
			return;
		}

		if (statOpinion < 0) {
			statOpinion = 0;
		}

		if (inmate) {
			say: {
				int p, delay;
				int textType, textCount;
				if (aiState == AI_ROAM) {
					p = 20;
					delay = 5;
					textType = -1;
					textCount = Game.TEXT_BANTER_COUNT;
				} else if (aiState == AI_MEAL && sitting) {
					p = 70;
					delay = 10;
					textType = Game.TEXT_CANTEEN;
					textCount = Game.TEXT_CANTEEN_COUNT;
				} else if (aiState == AI_GYM && training) {
					p = 50;
					delay = 7;
					textType = Game.TEXT_GYM;
					textCount = Game.TEXT_GYM_COUNT;
				} else if (aiState == AI_WAYPOINT && targetReached) {
					if (map.routine == SC_SHOWER_BLOCK) {
						p = 50;
						delay = 7;
						textType = Game.TEXT_SHOWER;
						textCount = Game.TEXT_SHOWER_COUNT;
					} else if (map.routine == SC_LOCKDOWN) {
						// TODO
						p = 50;
						delay = 7;
						textType = Game.TEXT_LOCKDOWN;
						textCount = Game.TEXT_LOCKDOWN_COUNT;
					} else {
						break say;
					}
				} else {
					break say;
				}
				if (dialogTimer == 0 && (nextDialogTimer == 0 || --nextDialogTimer == 0)) {
					if (rng.nextInt(p) != 0) {
						nextDialogTimer = TPS >> 1;
					} else {
						if (textType == -1) {
							dialog = map.getBanterText(rng.nextInt(textCount));
						} else {
							dialog = Game.getSpeechText(textType, rng.nextInt(textCount));
						}
						dialogTimer = (TPS * 2);
						dialogNeedLayout = true;
						nextDialogTimer = TPS * delay;
					}
				}
			}
		}
		if (map.prevRoutine != map.routine
				&& aiState != AI_ATTACK) {
			if ((inmate || (guard && (aiState != AI_ROAM || typedId < 3
					|| (map.routine == SC_LIGHTSOUT && bedX != 0 && bedY != 0)))
					|| bodyId == Textures.EMPLOYMENT_OFFICER || bodyId == Textures.DOCTOR)) {
				aiState = AI_RESET;
			} else if (guard && (map.prevRoutine == SC_MORNING_ROLLCALL
					|| map.prevRoutine == SC_AFTERNOON_ROLLCALL
					|| map.prevRoutine == SC_EVENING_ROLLCALL)
					&& ((typedId == 3 && map.shakedown1 != null && map.shakedown1.desk != 0)
					|| (typedId == 4 && map.shakedown2 != null && map.shakedown2.desk != 0))) {
				aiState = AI_SHAKEDOWN;
				correctPath = false;
			}
		}
		if (aiState == AI_RESET) {
			if (gymObjectIdx != -1 && gymObject == Objects.TRAINING_WEIGHT) {
				int idx = gymObjectIdx;
				map.objects[LAYER_GROUND][idx + 2] = (short) (12 | (map.objects[LAYER_GROUND][idx + 2] & 0xFF00));
				gymObjectIdx = -1;
			}
			if (training) {
				int seat = map.getSeatIndex(map.gymPositions, (x + 7) / TILE_SIZE, (y + 7) / TILE_SIZE);
				if (seat != -1 && map.gymPositions[seat + 1] == id) {
					map.gymPositions[seat + 1] = -1;
				}
				training = false;
			}
			if (sitting) {
				int seat = map.getSeatIndex(map.canteenSeatsPositions, (x + 7) / TILE_SIZE, (y + 7) / TILE_SIZE);
				if (seat != -1 && map.canteenSeatsPositions[seat + 1] == id) {
					map.canteenSeatsPositions[seat + 1] = -1;
				}
				sitting = false;
			}
//			angerTimer = TPS * 10 + rng.nextInt(TPS * 50);
//			aiWaitTimer = 0;
			targetReached = false;
			pathEndDir = -1;

			if (chaseTarget != null && chaseTarget.health > 0) {
				// start attacking
				aiState = AI_ATTACK;
			} else if ((guard || inmate) && outfitItem == Items.ITEM_NULL) {
				// outfit was stolen while unconscious, go change it
				aiState = AI_WAYPOINT;
				if (inmate) {
					if (map.solid[0][bedX + 1 + bedY * map.width] != COLL_NONE) {
						pathX = bedX - 1;
					} else {
						pathX = bedX + 1;
					}
					pathY = bedY;
					correctPath = false;
				} else {
					if (bedX == 0) {
						int obj = map.findObject(Objects.GUARD_BED, LAYER_GROUND, 0);
						pathX = map.objects[LAYER_GROUND][obj + 3];
						pathY = map.objects[LAYER_GROUND][obj + 4];
					} else {
						pathX = bedX;
						pathY = bedY;
					}
					correctPath = false;
				}
			} else if (guard) {
				// guards schedule
				if (map.routine == SC_LIGHTSOUT && bedX != 0 && bedY != 0) {
					aiState = AI_SLEEP;
					pathX = bedX;
					pathY = bedY;
					correctPath = false;
				} else if (typedId < 3) {
					// first three guards
					int pos = (typedId << 1) + 1;
					switch (map.routine) {
					case SC_MORNING_ROLLCALL:
					case SC_AFTERNOON_ROLLCALL:
					case SC_EVENING_ROLLCALL:
						// rollcall
						aiState = AI_WAYPOINT;
						aiWorkState = 0;
						pathX = map.guardRollcallPositions[pos];
						pathY = map.guardRollcallPositions[pos + 1];
//						pathEndDir = map.rollcallFace ? DIR_DOWN : DIR_UP;
						pathEndDir = -1;
						correctPath = false;
						break;
					case SC_BREAKFAST:
					case SC_EVENING_MEAL:
						// canteen
						aiState = AI_WAYPOINT;
						pathX = map.guardCanteenPositions[pos];
						pathY = map.guardCanteenPositions[pos + 1];
						correctPath = false;
						break;
					case SC_EXERCISE_PERIOD:
						// gym
						if (pos < map.guardGymPositions.length) {
							aiState = AI_WAYPOINT;
							pathX = map.guardGymPositions[pos];
							pathY = map.guardGymPositions[pos + 1];
						} else {
							aiState = AI_ROAM;
							nextRoamPos = true;
						}
						correctPath = false;
						break;
					case SC_SHOWER_BLOCK:
						// shower
						aiState = AI_WAYPOINT;
						pathX = map.guardShowerPositions[pos];
						pathY = map.guardShowerPositions[pos + 1];
						correctPath = false;
						break;
					default:
						// roam in other cases
						aiState = AI_ROAM;
						nextRoamPos = true;
						correctPath = false;
						break;
					}
				} else {
					// other guards always patrol
					aiState = AI_ROAM;
					nextRoamPos = true;
					correctPath = false;
				}
				if (animation == ANIM_LYING) {
					// reset animation state
					animation = ANIM_REGULAR;
				}
			} else if (inmate) {
				// inmates schedule
				switch (map.routine) {
				case SC_MORNING_ROLLCALL:
				case SC_AFTERNOON_ROLLCALL:
				case SC_EVENING_ROLLCALL: {
					// rollcall
					aiState = AI_WAYPOINT;
//					if (animation == ANIM_LYING) aiWaitTimer = TPS;
					int pos;
					if ((pos = rollcallPos++) >= map.rollcallPositions[0]) {
						pos = rollcallPos = 0;
					}
					pos = (pos << 1) + 1;
					pathX = map.rollcallPositions[pos];
					pathY = map.rollcallPositions[pos + 1];
					pathEndDir = map.rollcallFace ? DIR_UP : DIR_DOWN;
					correctPath = false;
					break;
				}
				case SC_BREAKFAST:
				case SC_EVENING_MEAL: {
					// canteen
					aiState = AI_MEAL;
					correctPath = false;
					sitting = false;
					break;
				}
				case SC_EXERCISE_PERIOD:
					// gym
					aiState = AI_GYM;
					correctPath = false;
					training = false;
					break;
				case SC_SHOWER_BLOCK:
					// shower
					aiState = AI_WAYPOINT;
					int pos;
					if ((pos = showerPos++) >= map.showerPositions[0]) {
						pos = showerPos = 0;
					}
					pos = (pos << 1) + 1;
					pathX = map.showerPositions[pos];
					pathY = map.showerPositions[pos + 1];
					correctPath = false;
					break;
				case SC_LIGHTSOUT:
					// sleep
					aiState = AI_SLEEP;
					pathX = bedX;
					pathY = bedY;
					correctPath = false;
					break;
				case SC_LOCKDOWN:
					// lockdown: go to cell, stay there
					aiState = AI_WAYPOINT;
					if (map.solid[0][bedX + 1 + bedY * map.width] != COLL_NONE) {
						pathX = bedX - 1;
					} else {
						pathX = bedX + 1;
					}
					pathY = bedY;
					correctPath = false;
					break;
				case SC_WORK_PERIOD:
					if (job != JOB_UNEMPLOYED) {
						// go to job
						aiState = AI_WORK;
						aiWorkState = 0;
						correctPath = false;
						nextRoamPos = true;
						jobQuota = 0;
						break;
					}
				default:
					// roam in other cases
					aiState = AI_ROAM;
					nextRoamPos = true;
					correctPath = false;
					break;
				}
				if (animation == ANIM_LYING || animation == ANIM_FOOD || animation == ANIM_WEIGHT) {
					// reset animation state
					animation = ANIM_REGULAR;
				}
			} else if (bodyId == Textures.EMPLOYMENT_OFFICER || bodyId == Textures.DOCTOR) {
				if (map.routine == SC_MORNING_ROLLCALL) {
					pathX = bedX;
					pathY = bedY;
					correctPath = false;
					xFloat = x = map.npcSpawnX * TILE_SIZE;
					yFloat = y = map.npcSpawnY * TILE_SIZE;
					hidden = false;
					aiState = AI_WAYPOINT;
				} else if (map.routine == SC_EVENING_ROLLCALL) {
					pathX = map.npcSpawnX;
					pathY = map.npcSpawnY;
					correctPath = false;
					aiState = AI_WAYPOINT;
				} else if (aiState != AI_WAYPOINT) {
					aiState = AI_IDLE;
				}
			}
			// TODO other npcs: warden, visitor
		}

		// guard heat cooldown
		if (heatTimer != 0) --heatTimer;

		if (guard && animation == ANIM_REGULAR && aiState != AI_ATTACK && ((tick + id) & 7) == 0) {
			int item = map.deleteItem((x + 7) / TILE_SIZE, (y + 7) / TILE_SIZE, layer);
			if (item != Items.ITEM_NULL) {
				item &= Items.ITEM_ID_MASK;
				if (item == Items.DIRT) {
					map.note = NOTE_SOLITARY;
					map.solitaryReason = REASON_DIRT;
				} else if (item == Items.WALL_BLOCK) {
					map.note = NOTE_SOLITARY;
					map.solitaryReason = REASON_WALL_BLOCK;
				}
			}
		}

		NPC player = map.player;
		npcVision: {
			if (((tick + id) & 3) != 0) break npcVision;
			if (!inmate && !guard) break npcVision;
			if (aiState == AI_ATTACK) break npcVision;

			if (player.layer == LAYER_GROUND && player.health > 0 && canSee(player)) {
				if (guard) {
					if (map.time < 8 * 60 && !map.lockdown && player.outfitId != Textures.OUTFIT_GUARD
							&& !player.isInZone(ZONE_PLAYER_CELL) && !map.sendToSolitary && !map.inSolitary) {
						// send player to solitary if they're not in cell during lights out
						map.note = NOTE_SOLITARY;
						map.solitaryReason = REASON_OUT_OF_CELL;
					} else if (map.heat >= 90 || map.lockdown || (statOpinion < 85 && (player.fighting != 0 || player.stealing != 0))
							|| map.action == ACT_CHIPPING || map.action == ACT_CUTTING || map.action == ACT_DIGGING
							|| map.action == ACT_CUTTING_VENT || map.action == ACT_UNSCREWING
							|| (map.action == ACT_SEARCHING && player.job != JOB_MAILMAN && player.job != JOB_LIBRARY)) {
						// guard attack player if they saw them stealing from others pocket
						//  or is searching others desk, except their job is mailman,
						//  or if heat is over 90 or lockdown is in progress
						aiState = AI_ATTACK;
						chaseTarget = player;
						aiWaitTimer = 0;
						map.playerSeenByGuards = true;

						StringBuffer sb = Game.stringBuffer;
						sb.setLength(0);
						heat(sb.append("Oi, ").append(player.name).append('!').toString(),
								map.action == ACT_CHIPPING || map.action == ACT_CUTTING || map.action == ACT_DIGGING
								|| map.action == ACT_CUTTING_VENT || map.action == ACT_UNSCREWING ? 99 : 30);
						if (map.lockdown && map.guardsDown < 3) {
							map.lockdown = false;
						}
					} else if (heatTimer == 0 && player.health > 0) {
						if (player.outfitId == Textures.OUTFIT_GUARD) {
							// increase heat a little, if seeing player in disguise
							if (map.heatTimer == 0) {
								map.heat += 3;
								map.heatTimer = TPS;
								map.animateHeat = TPS >> 1;
							}
						} else if (player.climbed) {
							// guard warns player if they're standing on desk or table
							int r = rng.nextInt(3);
							heat(r == 0 ? "Get off that table!" : r == 1 ? "Get down from there" : "Oi! Get down!", 10);
						} else if (player.carry != null) {
							// guard warns player if they're carrying stunned npc
							heat(rng.nextInt(2) == 0 ? "Drop it!" : "Put that down!", 10);
						} else if (player.job != JOB_MAILMAN && player.job != JOB_LIBRARY
								&& !map.inZones[ZONE_PLAYER_CELL] && !map.inZones[ZONE_JANITOR]
								&& !map.inZones[ZONE_GARDENING] && !map.inZones[ZONE_SHU]
								&& (map.inZones[ZONE_CELLS1] || map.inZones[ZONE_CELLS2] || map.inZones[ZONE_CELLS3]
								|| map.inZones[ZONE_CELLS4] || map.inZones[ZONE_CELLS5])) {
							// guard warns player if they're in wrong cell
							StringBuffer sb = Game.stringBuffer;
							sb.setLength(0);
							heat(sb.append("Get out of that cell ").append(player.name).append('!').toString(), 10);
						} else if (player.outfitItem == Items.ITEM_NULL) {
							StringBuffer sb = Game.stringBuffer;
							sb.setLength(0);
							heat(sb.append("Get some clothes on ").append(player.name).append('!').toString(), 10);
						} else if (map.routineHeatCooldown == 0) {
							// hurry up the player to scheduled place
							onPlace: {
								switch (map.routine) {
								case SC_MORNING_ROLLCALL:
								case SC_AFTERNOON_ROLLCALL:
								case SC_EVENING_ROLLCALL:
									if (player.isInZone(ZONE_ROLLCALL))
										break onPlace;
									break;
								case SC_BREAKFAST:
								case SC_EVENING_MEAL:
									if (player.isInZone(ZONE_CANTEEN))
										break onPlace;
									break;
								case SC_EXERCISE_PERIOD:
									if (player.isInZone(ZONE_GYM))
										break onPlace;
									break;
								case SC_SHOWER_BLOCK:
									if (player.isInZone(ZONE_SHOWER))
										break onPlace;
									break;
								case SC_WORK_PERIOD: {
									onJob: {
										if (player.jobQuota >= MAX_JOB_QUOTA) break onJob;

										switch (player.job) {
										case JOB_LAUNDRY:
											if (player.isInZone(ZONE_LAUNDRY))
												break onJob;
											break;
										case JOB_KITCHEN:
											if (player.isInZone(ZONE_KITCHEN))
												break onJob;
											break;
										case JOB_WOODSHOP:
											if (player.isInZone(ZONE_WOODSHOP))
												break onJob;
											break;
										case JOB_METALSHOP:
											if (player.isInZone(ZONE_METALSHOP))
												break onJob;
											break;
										case JOB_TAILOR:
											if (player.isInZone(ZONE_TAILORSHOP))
												break onJob;
											break;
										case JOB_DELIVERIES:
											if (player.isInZone(ZONE_DELIVERIES))
												break onJob;
											break;
										default:
											break onJob;
										}

										StringBuffer sb = Game.stringBuffer;
										sb.setLength(0);
										heat(sb.append("Get to work  ").append(player.name).append('!').toString(), 10);
									}
									break onPlace;
								}
								default:
									break onPlace;
								}

								StringBuffer sb = Game.stringBuffer;
								sb.setLength(0);
								heat(sb.append("Move it ").append(player.name).toString(), 10);
							}
						}
					}
//				} else if (inmate) {
				}
			}

			NPC[] chars = map.chars;
			int n = chars.length;
			boolean attack = (targetReached || !correctPath || aiState == AI_ROAM)
					&& map.inmatesDown < 4 && aiState != AI_WAYPOINT && aiState != AI_SLEEP
					&& angerTimer == 0;
			if (attack && rng.nextInt(120 - map.fightFreq * 20) != 0) {
				angerTimer = TPS * 4;
				attack = false;
			}

			if (guard || attack) {
				for (int i = 1; i < n; ++i) {
					NPC other = chars[i];
					if (other == null || other == this || other.guard || other.health <= 0 || !canSee(other)) {
						continue;
					}

					if (guard) {
						// attack if inmate is fighting
						if (other.fighting != 0) {
							aiState = AI_ATTACK;
							chaseTarget = other;
							aiWaitTimer = 0;
							StringBuffer sb = Game.stringBuffer;
							sb.setLength(0);
							heat(sb.append("Oi! ").append(other.name).toString(), 0);
							break;
						}
					} else if (inmate && other.inmate) {
						// attack someone in random interval if not busy
						if (attack && rng.nextInt(map.inmates) == 0) {
							animation = ANIM_REGULAR;
							aiState = AI_RESET;
							chaseTarget = other;
							break;
						}
					}
				}
			}
//			if (attack && found) {
//				angerTimer = TPS + rng.nextInt(TPS * 3);
//			}
		}

		// TODO scan area for illegal items
//		itemVision: {
//			if (!guard) break itemVision;
//			if (((tick + id) & 7) != 0) break itemVision;
//			if (aiState == AI_ATTACK) break itemVision;
//
//		}

		boolean targetReached = this.targetReached;
		if (!targetReached && correctPath) {
			int dx = pathX * TILE_SIZE - x, dy = pathY * TILE_SIZE - y + 5;
			targetReached = this.targetReached = dx * dx + dy * dy <= TILE_SIZE * 2 + rng.nextInt(10);
		}

		if (aiState == AI_ROAM) {
			// roam: walk around points on the map
			if (((tick + id) & 3) == 0) {
				if (nextRoamPos) {
					int idx;
					short[] arr;
					if (guard) {
						arr = map.guardRoamPositions;
						if ((idx = guardRoamPos++) >= arr[0]) {
							idx = guardRoamPos = 0;
						}
					} else {
						arr = map.roamPositions;
						if ((idx = inmateRoamPos++) >= arr[0]) {
							idx = inmateRoamPos = 0;
						}
					}
					idx = (idx << 1) + 1;
					pathX = arr[idx];
					pathY = arr[idx + 1];
					nextRoamPos = false;
					if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, inmate, path)
							// fallback
							|| (inmate && map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path))) {
						correctPath = true;
						pathStep = 0;
					} else {
						if (LOGGING) Profiler.log(debugName() + " cannot pathfind to roam");
						correctPath = false;
						nextRoamPos = true;
						this.targetReached = false;
					}
				} else if (targetReached) {
					aiWaitTimer = TPS * 2;
					nextRoamPos = true;
					this.targetReached = false;
					correctPath = false;
				}
			}
		} else if (aiState == AI_WAYPOINT) {
			// waypoint: go to point, stay there
			if (targetReached) {
				if (guard && typedId == 0 && (map.routine == SC_MORNING_ROLLCALL
						|| map.routine == SC_AFTERNOON_ROLLCALL
						|| map.routine == SC_EVENING_ROLLCALL)) {
					if (dialogTimer == 0 && (nextDialogTimer == 0 || --nextDialogTimer == 0)) {
						if (rng.nextInt(2) != 0) {
							nextDialogTimer = TPS >> 1;
						} else {
							if (aiWorkState == Game.TEXT_ROLLCALL_NAMES) {
								// shakedown names
								NPC npc1 = map.pickRandomNPC(false, false);
								if (npc1 != map.player && statOpinion < 40 && rng.nextInt(3) == 0) {
									npc1 = map.player;
								}
								NPC npc2;
								do {
									npc2 = map.pickRandomNPC(false, false);
								} while (npc1 == npc2);

								StringBuffer sb = Game.stringBuffer;
								sb.setLength(0);
								dialog = sb.append(npc1.name).append(" and ").append(npc2.name).toString();

								map.shakedown1 = npc1;
								map.shakedown2 = npc2;
							} else {
								int count;
								if (aiWorkState == Game.TEXT_ROLLCALL_COMMENCE) {
									count = map.map == MAP_PERKS ? Game.TEXT_ROLLCALL_COMMENCE_MINSEC_COUNT : Game.TEXT_ROLLCALL_COMMENCE_COUNT;
								} else if (aiWorkState == Game.TEXT_ROLLCALL_SHAKEDOWNS) {
									count = Game.TEXT_ROLLCALL_SHAKEDOWNS_COUNT;
								} else if (aiWorkState == Game.TEXT_ROLLCALL_BANTER) {
									count = map.map == MAP_PERKS ? Game.TEXT_ROLLCALL_BANTER_MINSEC_COUNT : Game.TEXT_ROLLCALL_BANTER_COUNT;
								} else {
									// should not be reachable
									return;
								}
								dialog = Game.getRollcallText(aiWorkState, rng.nextInt(count), map.map == MAP_PERKS);
							}
							nextDialogTimer = 2 * TPS;
							dialogTimer = 2 * TPS;
							if (aiWorkState != Game.TEXT_ROLLCALL_BANTER) aiWorkState++;
						}
					}
				}
				if (outfitItem == Items.ITEM_NULL) {
					outfitId = guard ? Textures.OUTFIT_GUARD : Textures.OUTFIT_INMATE;
					outfitItem = guard ? Items.GUARD_OUTFIT | Items.ITEM_DEFAULT_DURABILITY
							: (Items.INMATE_OUTFIT | Items.ITEM_DEFAULT_DURABILITY);
					aiState = AI_RESET;
					aiWaitTimer = TPS;
				}
				if (pathEndDir != -1) {
					direction = pathEndDir;
				} else if (correctPath && guard && typedId < 3) {
					face: {
						int zone;
						switch (map.routine) {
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
						case SC_EXERCISE_PERIOD:
							zone = ZONE_GYM;
							break;
						case SC_SHOWER_BLOCK:
							zone = ZONE_SHOWER;
							break;
						default:
							break face;
						}
						zone = (zone - 1) << 2;
						moveTowards((map.zones[zone] + map.zones[zone + 2]) / 2, (map.zones[zone + 1] + map.zones[zone + 3]) / 2, 0.1f);
					}
				}
				correctPath = false;
			} else if (!correctPath && ((tick + id) & 7) == 0) {
				if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
					correctPath = true;
					pathStep = 0;
				} else if (LOGGING) {
					Profiler.log(debugName() + " cannot pathfind to waypoint");
				}
			}
		} else if (aiState == AI_SLEEP) {
			// sleep: go to own bed, sleep
			pathX = bedX;
			pathY = bedY;
			if (x / TILE_SIZE == pathX && (y + 5) / TILE_SIZE == pathY) {
				// stay at the point
				animation = ANIM_LYING;
				if (x != bedX * TILE_SIZE || y != bedY * TILE_SIZE + 2) {
					animateToX = bedX * TILE_SIZE;
					animateToY = bedY * TILE_SIZE + 2;
				}
				correctPath = false;
			} else if (!correctPath && ((tick + id) & 3) == 0) {
				if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
					correctPath = true;
					pathStep = 0;
				} else if (LOGGING) {
					Profiler.log(debugName() + " cannot pathfind to sleep");
				}
			}
		} else if (aiState == AI_MEAL) {
			// meal: go to serving table, take food, go to free seat
			if (((tick + id) & 7) == 0) {
				if (animation == ANIM_FOOD) {
					if (!correctPath && !sitting) {
						// find free seat
						while (true) {
							// FIXME will stuck in in infinite loop if there are no free seats
							int pos;
							if ((pos = canteenSeatPos++) >= map.canteenSeatsPositions[0]) {
								pos = canteenSeatPos = 0;
							}
							pos = (pos << 1) + 1;
							if (map.canteenSeatsPositions[pos + 1] != -1) {
								continue;
							}
							pos = map.canteenSeatsPositions[pos];
							pathX = pos & 0xFF;
							pathY = (pos >> 8) & 0xFF;
							break;
						}
						pathEndDir = map.solid[LAYER_GROUND][pathX + (pathY + 1) * map.width] == COLL_TABLE ? DIR_DOWN : DIR_UP;
						aiWaitTimer = TPS >> 2;
					}
					if (x / TILE_SIZE == pathX && (y + 5) / TILE_SIZE == pathY) {
						correctPath = false;

						if (!sitting) {
							int seat = map.getSeatIndex(map.canteenSeatsPositions, pathX, pathY);
							if (map.canteenSeatsPositions[seat + 1] == -1) {
								map.canteenSeatsPositions[seat + 1] = (short) id;
								animateToX = pathX * TILE_SIZE;
								animateToY = pathY * TILE_SIZE;
								sitting = true;
								direction = pathEndDir;
							}
						}
					} else if (!correctPath) {
						if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
							correctPath = true;
							pathStep = 0;
						} else if (LOGGING) {
							Profiler.log(debugName() + " cannot pathfind to seat");
						}
					}
				} else {
					if (!correctPath) {
						int pos;
						if ((pos = canteenServingPos++) >= map.canteenServingPositions[0]) {
							pos = canteenServingPos = 0;
						}
						pos = (pos << 1) + 1;
						pathX = map.canteenServingPositions[pos];
						pathY = map.canteenServingPositions[pos + 1];
					}
					if (targetReached) {
						animation = ANIM_FOOD;
						correctPath = false;
					} else if (!correctPath && ((tick + id) & 3) == 0) {
						if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
							correctPath = true;
							pathStep = 0;
						} else if (LOGGING) {
							Profiler.log(debugName() + " cannot pathfind to serving");
						}
					}
				}
			}
		} else if (aiState == AI_GYM) {
			// gym: go to free object and start training animation
			if (((tick + id) & 7) == 0) {
				if (!correctPath && !training) {
					// find free seat
					while (true) {
						// FIXME will stuck in in infinite loop if there are no free seats
						int pos;
						if ((pos = gymPos++) >= map.gymPositions[0]) {
							pos = gymPos = 0;
						}
						pos = (pos << 1) + 1;
						if (map.gymPositions[pos + 1] != -1) {
							continue;
						}
						pos = map.gymPositions[pos];
						pathX = pos & 0xFF;
						pathY = (pos >> 8) & 0xFF;
						break;
					}

					int idx = map.getObjectIdxAt(pathX, pathY, LAYER_GROUND);
					int obj = map.objects[LAYER_GROUND][idx + 1];
					gymObjectIdx = idx;
					gymObject = obj;
					if (obj == Objects.TRAINING_TREADMILL) {
						pathEndDir = DIR_RIGHT;
					} else {
						pathEndDir = DIR_DOWN;
					}
				}
				if (training && animation == ANIM_WEIGHT) {
					if (rng.nextInt(2) == 0 && ++trainingFrame == 20) {
						trainingFrame = 0;
					}
				} else if (x / TILE_SIZE == pathX && (y + 5) / TILE_SIZE == pathY) {
					correctPath = false;

					if (!training) {
						int seat = map.getSeatIndex(map.gymPositions, pathX, pathY);
						if (map.gymPositions[seat + 1] == -1) {
							map.gymPositions[seat + 1] = (short) id;
							animateToX = pathX * TILE_SIZE;
							animateToY = pathY * TILE_SIZE;
							if (pathEndDir == DIR_RIGHT) {
								// treadmill
								animateToX -= 4;
								animateToY -= 4;
							} else {
								animation = ANIM_WEIGHT;
								trainingFrame = 0;
							}
							if (gymObjectIdx != -1 && gymObject == Objects.TRAINING_WEIGHT) {
								int idx = gymObjectIdx;
								map.objects[LAYER_GROUND][idx + 2] = (short) (13 | (map.objects[LAYER_GROUND][idx + 2] & 0xFF00));
							}
							training = true;
							direction = pathEndDir;
						}
					}
				} else if (!correctPath && !training) {
					if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
						correctPath = true;
						pathStep = 0;
					} else if (LOGGING) {
						Profiler.log(debugName() + " cannot pathfind to gym");
					}
				}
			}
		} else if (aiState == AI_WORK) {
			work:
			{
				if (((tick + id) & 7) != 0) break work;

				switch (job) {
				case JOB_JANITOR:
				case JOB_GARDENING: {
					if (nextRoamPos) {
						pathX = map.dirt[0];
						pathY = map.dirt[1];
						nextRoamPos = false;
						if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, inmate, path)
								// fallback
								|| map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
							correctPath = true;
							pathStep = 0;
						} else {
							if (LOGGING) Profiler.log(debugName() + " cannot pathfind to job " + Game.jobStrings[job]);
							correctPath = false;
							nextRoamPos = true;
							this.targetReached = false;
						}
					} else if (targetReached) {
						aiWaitTimer = TPS * 2;
						nextRoamPos = true;
						this.targetReached = false;
						correctPath = false;
						map.updateDirt(0);
						jobQuota += MAX_JOB_QUOTA / 10;
					}
					break;
				}
				case JOB_METALSHOP:
				case JOB_LAUNDRY:
				case JOB_KITCHEN: {
					int obj;
					int i = aiWorkState;
					if (!correctPath) {
						switch (job) {
						case JOB_METALSHOP:
							obj = i == 0 ? Objects.JOB_RAW_METAL : i == 1 ? Objects.JOB_METAL_TOOLS : Objects.JOB_PREPARED_METAL;
							break;
						case JOB_LAUNDRY:
							obj = i == 0 ? Objects.JOB_DIRTY_LAUNDRY : i == 1 ? Objects.WASHING_MACHINE : Objects.JOB_CLEAN_LAUNDRY;
							break;
						case JOB_KITCHEN:
							obj = i == 0 ? Objects.FREEZER : i == 1 ? Objects.OVEN : Objects.SERVING_TABLE;
							break;
						default:
							break work;
						}

						obj = map.findObject(obj, LAYER_GROUND, 0);
						if (obj == -1) {
							if (LOGGING) Profiler.log(debugName() + " missing object for job " + Game.jobStrings[job]);
							break work;
						}

						int x = map.objects[LAYER_GROUND][obj + 3];
						int y = map.objects[LAYER_GROUND][obj + 4];

						solid: {
							if (map.solid[LAYER_GROUND][x + y * map.width] != COLL_NONE) {
								for (int n = 0; n < 8; ++n) {
									int ox = Game.PATH_DIR_POSITIONS[(7 - n) << 1];
									int oy = Game.PATH_DIR_POSITIONS[((7 - n) << 1) + 1];
									if (map.solid[LAYER_GROUND][x + ox + (y + oy) * map.width] == COLL_NONE) {
										x += ox;
										y += oy;
										break solid;
									}
								}
							} else break solid;

							if (LOGGING) Profiler.log(debugName() + " no way to object " + obj + " for job " + Game.jobStrings[job]);
							break work;
						}
						pathX = x;
						pathY = y;

						if (map.pathfind(this.x / TILE_SIZE, (this.y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
							correctPath = true;
							pathStep = 0;
						} else if (LOGGING) {
							Profiler.log(debugName() + " cannot pathfind to job " + Game.jobStrings[job]);
						}
					} else if (targetReached) {
						if (++aiWorkState == 3) {
							aiWorkState = 0;
							jobQuota += MAX_JOB_QUOTA / 10;
						}
						aiWaitTimer = TPS * 2;
						this.targetReached = false;
						correctPath = false;
					}
					break;
				}
				case JOB_WOODSHOP:
				case JOB_TAILOR:
				case JOB_DELIVERIES:
				case JOB_MAILMAN:
				case JOB_LIBRARY: {
					int obj;
					int i = aiWorkState;
					if (!correctPath) {
						switch (job) {
						case JOB_WOODSHOP:
							obj = i == 0 ? Objects.JOB_RAW_WOOD : Objects.JOB_PREPARED_WOOD;
							break;
						case JOB_TAILOR:
							obj = i == 0 ? Objects.JOB_FABRIC_CHEST : Objects.JOB_CLOTHING_STORAGE;
							break;
						case JOB_DELIVERIES:
							obj = i == 0 ? Objects.JOB_DELIVERIES_TRUCK :
									rng.nextInt(2) == 0 ? Objects.JOB_DELIVERIES_BLUE_BOX : Objects.JOB_DELIVERIES_RED_BOX;
							break;
						case JOB_MAILMAN:
							obj = i == 0 ? Objects.JOB_MAILROOM_FILE : Objects.DESK;
							break;
						case JOB_LIBRARY:
							obj = i == 0 ? Objects.JOB_BOOK_CHEST : Objects.DESK;
							break;
						default:
							break work;
						}

						int x, y;
						if (obj == Objects.DESK) {
							int desk = map.pickRandomNPC(false, false).desk;
							if (desk == 0) break work;

							obj = map.containers[desk];
						} else {
							obj = map.findObject(obj, LAYER_GROUND, 0);
						}
						if (obj == -1) break work;

						x = map.objects[LAYER_GROUND][obj + 3];
						y = map.objects[LAYER_GROUND][obj + 4];

						solid: {
							if (map.solid[LAYER_GROUND][x + y * map.width] != COLL_NONE) {
								for (int n = 0; n < 4; ++n) {
									int ox = Game.PATH_DIR_POSITIONS[(3 - n) << 1];
									int oy = Game.PATH_DIR_POSITIONS[((3 - n) << 1) + 1];
									if (map.solid[LAYER_GROUND][x + ox + (y + oy) * map.width] == COLL_NONE) {
										x += ox;
										y += oy;
										break solid;
									}
								}
							} else break solid;

							break work;
						}
						pathX = x;
						pathY = y;
						if (map.pathfind(this.x / TILE_SIZE, (this.y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
							correctPath = true;
							pathStep = 0;
						} else if (LOGGING) {
							Profiler.log(debugName() + " cannot pathfind to job " + Game.jobStrings[job]);
						}
					} else if (targetReached) {
						if (++aiWorkState == 2) {
							aiWorkState = 0;
							jobQuota += MAX_JOB_QUOTA / 10;
						}
						aiWaitTimer = TPS * 2;
						this.targetReached = false;
						correctPath = false;
					}
					break;
				}
				}
			}
		} else if (aiState == AI_SHAKEDOWN) {
			if (!correctPath) {
				desk: {
					NPC npc;
					if (typedId == 4) {
						npc = map.shakedown2;
						map.shakedown2 = null;
					} else {
						npc = map.shakedown1;
						map.shakedown1 = null;
					}
					if (npc == null || npc.desk == 0) break desk;
					int obj = map.containers[aiWorkState = npc.desk];
					if (obj == -1) break desk;

					int x = map.objects[LAYER_GROUND][obj + 3];
					int y = map.objects[LAYER_GROUND][obj + 4];

					for (int n = 0; n < 4; ++n) {
						int ox = Game.PATH_DIR_POSITIONS[(3 - n) << 1];
						int oy = Game.PATH_DIR_POSITIONS[((3 - n) << 1) + 1];
						if (map.solid[LAYER_GROUND][x + ox + (y + oy) * map.width] == COLL_NONE) {
							x += ox;
							y += oy;
							break;
						}
					}

					if (map.pathfind(this.x / TILE_SIZE, (this.y + 5) / TILE_SIZE, direction, pathX = x, pathY = y, false, path)) {
						correctPath = true;
						pathStep = 0;
					} else if (LOGGING) {
						Profiler.log(debugName() + " cannot pathfind to desk " + npc);
					}
				}

				if (!correctPath) {
					aiState = AI_RESET;
				}
			} else if (targetReached) {
				if (aiWorkState != 0 && map.removeIllegalItems(aiWorkState) && aiWorkState == player.desk) {
					map.note = NOTE_SOLITARY;
					map.solitaryReason = REASON_CONTRABAND;
				}

				aiWaitTimer = TPS * 2;
				this.targetReached = false;
				correctPath = false;
				aiState = AI_RESET;
			}
		} else if (aiState == AI_CHECK) {
			if (!correctPath) {
				if (map.pathfind(this.x / TILE_SIZE, (this.y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
					correctPath = true;
					pathStep = 0;
				} else {
					aiState = AI_RESET;
					if (LOGGING) {
						Profiler.log(debugName() + " cannot pathfind to check " + pathX + " " + pathY);
					}
				}
			} else if (targetReached) {
				aiWaitTimer = TPS * 2;
				this.targetReached = false;
				correctPath = false;
				aiState = AI_RESET;
			}
		}

		if (chaseTarget != null) {
			// chase
			int tx = chaseTarget.x, ty = chaseTarget.y;
			int dx = tx - x, dy = ty - y;
			int dist = dx * dx + dy * dy;
			if (dist > NPC_CHASE_LOSE_DISTANCE || chaseTarget.health <= 0) {
				// target lost
				aiState = AI_RESET;
				chaseTarget = null;
				correctPath = false;
				aiWaitTimer = TPS;
			} else if (!correctPath || (tick & 7) == 0) {
				if (dist > TILE_SIZE * TILE_SIZE) {
					// pick random offsets of position
					if (tick % TPS == 0) {
						targetOffsetX = rng.nextInt(30) - 15;
						targetOffsetY = rng.nextInt(30) - 15;
					}
					tx += targetOffsetX;
					ty += targetOffsetY;
					pathX = (tx + 7) / TILE_SIZE;
					pathY = (ty + 7) / TILE_SIZE;
					if (map.solid[LAYER_GROUND][pathX + pathY * map.width] != COLL_NONE) {
						// if offset is solid, pick original position
						tx = chaseTarget.x;
						ty = chaseTarget.y;
						pathX = (tx + 7) / TILE_SIZE;
						pathY = (ty + 7) / TILE_SIZE;
					}
					path: {
						if ((map.solid[LAYER_GROUND][pathX + pathY * map.width] & COLL_BIT_SOLID_AI) != 0) {
							solid: {
								for (int n = 0; n < 4; ++n) {
									int ox = Game.PATH_DIR_POSITIONS[n << 1];
									int oy = Game.PATH_DIR_POSITIONS[(n << 1) + 1];
									if (map.solid[LAYER_GROUND][pathX + ox + (pathY + oy) * map.width] == COLL_NONE) {
										pathX += ox;
										pathY += oy;
										break solid;
									}
								}

								if (LOGGING)
									Profiler.log(debugName() + " cannot pathfind to target " + chaseTarget.debugName() + " at " + pathX + " " + pathY);
								correctPath = false;
								break path;
							}
						}
						if (map.pathfind(x / TILE_SIZE, (y + 5) / TILE_SIZE, direction, pathX, pathY, false, path)) {
							correctPath = true;
							pathStep = 0;
						} else {
							if (LOGGING)
								Profiler.log(debugName() + " cannot pathfind to target " + chaseTarget.debugName() + " at " + pathX + " " + pathY);
							correctPath = false;
						}
					}
				} else if (!chaseTarget.ai && chaseTarget.layer != LAYER_GROUND) {
					aiState = AI_RESET;
					chaseTarget = null;
					correctPath = false;
					aiWaitTimer = TPS;
				} else if (dist > (TILE_SIZE * TILE_SIZE) / 3) {
					moveTowards(tx, ty, NPC_SPEED);
				}
			}
		}

		// cooldown
		if (aiWaitTimer != 0 && --aiWaitTimer != 0) {
			return;
		}

		// follow path
		if (correctPath) {
			int n = path[0];
			if (n >= 4 && (pathStep << 1) + 4 < n) {
				n -= (pathStep << 1) + 4;
				int px = path[n];
				int py = path[n + 1];

				if (((tick + id) & 7) == 0) {
					aiSpeed = (other ? OTHER_NPC_SPEED : NPC_SPEED) * (0.8f + rng.nextFloat() * 0.4f);
				}

				moveTowards(px * TILE_SIZE, py * TILE_SIZE, aiSpeed);

				if (x / TILE_SIZE == px && ((y + 5) / TILE_SIZE) == py && n != 1) {
					++pathStep;
				}
			} else if (aiState == AI_ROAM) {
				nextRoamPos = true;
			}
		} else if (aiState == AI_ROAM) {
			nextRoamPos = true;
		}
	}

	// move towards point smoothly
	private void moveTowards(int tx, int ty, float speed) {
		if (xFloat == -1 || yFloat == -1) {
			xFloat = x;
			yFloat = y;
		}

		float dx = tx - xFloat;
		float dy = ty - yFloat;
		float distance = (float) Math.sqrt(dx * dx + dy * dy);

		if (distance <= speed) {
			xFloat = tx;
			yFloat = ty;
		} else {
			xFloat += (dx / distance) * speed;
			yFloat += (dy / distance) * speed;
		}

		this.x = (int) xFloat;
		this.y = (int) yFloat;

		if (Math.abs(dx) > Math.abs(dy)) {
			direction = dx > 0 ? DIR_RIGHT : DIR_LEFT;
		} else {
			direction = dy > 0 ? DIR_DOWN : DIR_UP;
		}
	}

	// check if player is free to go on position offset
	boolean checkCollision(int x, int y) {
		x = ((int) this.x + x) / TILE_SIZE;
		y = ((int) this.y + y) / TILE_SIZE;
		if (x < 0 || y < 0 || x >= map.width || y >= map.height) {
			return false;
		}
		byte s = map.solid[layer][x + y * map.width];
		if (s == COLL_NONE || s == COLL_NOT_SOLID_INTERACT || s == COLL_DIGGED_WALL) {
			return false;
		}
		if (s == COLL_SOLID || s == COLL_SOLID_TRANSPARENT || s == COLL_SOLID_INTERACT || s == COLL_WALL_INTERACT) {
			canClimb = false;
			return true;
		}
		if (this.ai) {
			return (s & COLL_BIT_SOLID_AI) != 0;
		}
		if (s == COLL_DETECTOR && carry != null) {
			canClimb = false;
			return true;
		}
		if (climbed && (s == COLL_DESK || s == COLL_TABLE || s == COLL_CHEST)) {
			return false;
		}
		if (s == COLL_GYM) {
			return true;
		}
		if (s == COLL_DOOR || s == COLL_DOOR_STAFF) {
			canClimb = false;
			int idx = map.getObjectIdxAt(x, y, layer);
			int obj = map.objects[layer][idx + 1];

			// TODO make sure player wouldn't get stuck in closed doors
			if (lastDoor == idx) {
				return false;
			}
			if (map.carryingObject != -1) {
				return true;
			}
			if (obj == Objects.DOOR_PRISON_ENTRANCE) {
				return !map.entranceOpen;
			}
			int slot = -1;
			boolean collide;
			key: {
				if (obj == Objects.DOOR_CELL) {
					collide = map.cellsClosed
							&& (slot = hasItem(Items.CELL_KEY)) == -1
							&& (slot = hasItem(Items.PLASTIC_CELL_KEY)) == -1;
					break key;
				}
				if (obj == Objects.DOOR_OUTSIDE) {
					collide = (map.time < 10 * 60 || map.time >= 22 * 60)
							&& (slot = hasItem(Items.ENTRANCE_KEY)) == -1
							&& (slot = hasItem(Items.PLASTIC_ENTRANCE_KEY)) == -1;
					break key;
				}
				if (obj == Objects.DOOR_STAFF) {
					collide = (slot = hasItem(Items.STAFF_KEY)) == -1
							&& (slot = hasItem(Items.PLASTIC_STAFF_KEY)) == -1;
					break key;
				}
				if (obj == Objects.DOOR_UTILITY || obj == Objects.DOOR_UTILITY_VENT) {
					collide = (slot = hasItem(Items.UTILITY_KEY)) == -1
							&& (slot = hasItem(Items.PLASTIC_UTILITY_KEY)) == -1;
					break key;
				}
				// job doors
				switch (job) {
				case JOB_LAUNDRY:
					if (obj == Objects.DOOR_LAUNDRY)
						return false;
					break;
				case JOB_KITCHEN:
					if (obj == Objects.DOOR_KITCHEN)
						return false;
					break;
				case JOB_WOODSHOP:
					if (obj == Objects.DOOR_WOODSHOP)
						return false;
					break;
				case JOB_METALSHOP:
					if (obj == Objects.DOOR_METALSHOP)
						return false;
					break;
				case JOB_TAILOR:
					if (obj == Objects.DOOR_TAILORSHOP)
						return false;
					break;
				case JOB_DELIVERIES:
					if (obj == Objects.DOOR_DELIVERIES)
						return false;
					break;
				case JOB_JANITOR:
					if (obj == Objects.DOOR_JANITOR)
						return false;
					break;
				case JOB_GARDENING:
					if (obj == Objects.DOOR_GARDENING)
						return false;
					break;
				case JOB_MAILMAN:
					if (obj == Objects.DOOR_MAILROOM)
						return false;
					break;
				}
				collide = (slot = hasItem(Items.WORK_KEY)) == -1
						&& (slot = hasItem(Items.PLASTIC_WORK_KEY)) == -1;
			}
			if (slot != -1 && map.usedKeySlot == -1) {
				map.usedKeySlot = slot;
			}
			return collide;
		}
		if (!climbed && (s == COLL_DESK || s == COLL_TABLE || s == COLL_CHEST)) {
			if (!wasTryingToMove && canClimb) {
				climb = true;
				return false;
			}
			return true;
		}
		if ((s & COLL_BIT_SOLID_AI) != 0) {
			canClimb = false;
			return true;
		}
		canClimb = false;
		return false;
	}

	byte getCollision(int x, int y, boolean act) {
		x = ((int) this.x + x) / TILE_SIZE;
		y = ((int) this.y + y) / TILE_SIZE;
		if (x < 0 || y < 0 || x >= map.width || y >= map.height) {
			return COLL_NONE;
		}
		byte b = map.solid[layer][x + y * map.width];
		if (!act) {
			if (b == COLL_NONE && layer == LAYER_ROOF && map.tiles[layer][x + y * map.width] != COLL_NONE) {
				// check if not on floor
				b = COLL_ROOF;
			}
			if (b == COLL_DOOR || b == COLL_DOOR_STAFF) {
				int idx = map.getObjectIdxAt(x, y, layer);
				if (lastDoor != -1 && lastDoor != idx) {
					map.objects[layer][lastDoor + 2] &= ~(1 << 12);
				}
				map.objects[layer][idx + 2] |= 1 << 12;
				lastDoor = idx;
			}
			if (b == COLL_SHOWER) {
				int idx = map.getObjectIdxAt(x, y, layer);

				if (lastShower != -1 && lastShower != idx) {
					map.objects[layer][lastShower + 2] |= 1 << 12;
				}
				map.objects[layer][idx + 2] &= ~(1 << 12);
				lastShower = idx;
			}
		}

		return b;
	}

	boolean canSee(NPC other) {
		if (layer != LAYER_GROUND || other.inCabinet) {
			// player can't be seen if on other map layer or hiding in cabinet
			return false;
		}
		int dx = this.x - other.x;
		int dy = this.y - other.y;
		if (dx * dx + dy * dy > NPC_VIEW_DISTANCE) {
			// too far
			return false;
		}

		return canSee((other.x + 7) / TILE_SIZE,  (other.y + 5) / TILE_SIZE);
	}

	boolean canSee(int x2, int y2) {
		int x0, y0;
		int x1 = x0 = (this.x + 7) / TILE_SIZE, y1 = y0 = (this.y + 5) / TILE_SIZE;
		int w = map.width;
		int h = map.height;
		byte[] solid = map.solid[layer];

		int dx = Math.abs(x2 - x0);
		int dy = Math.abs(y2 - y0);

		int sx = (x0 < x2) ? 1 : -1;
		int sy = (y0 < y2) ? 1 : -1;

		int e = dx - dy;

		while (true) {
			if (x1 == x2 && y1 == y2) {
				return true;
			}
			if ((x1 != x0 || y1 != y0)
					&& x1 >= 0 && y1 >= 0 && x1 < w && y1 < h) {
				byte s = solid[x1 + y1 * w];
				if (s == COLL_SOLID || s == COLL_POSTER || s == COLL_WALL_INTERACT) {
					return false;
				}
				if (guard && s == COLL_DIGGED_WALL) {
					map.note = NOTE_SOLITARY;
					map.solitaryReason = REASON_WALL;
					return false;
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
	}

	// give player a warn
	private void heat(String dialog, int amount) {
		heatTimer = TPS * 3;
		if (amount > 0) {
			map.heat += amount;
			if (map.heat > 99) map.heat = 99;
			map.animateHeat = TPS >> 1;
		}
		if (dialog != null) {
			this.dialog = dialog;
			dialogTimer = TPS * 2;
		}
		if (amount > 0 || visible) {
//			map.addHitMarker(-104, x + 9, y - 7);
			Sound.playEffect(Sound.SFX_LOSE);
		}
	}
	
	void damage(NPC source, int n) {
		if (n < 1) n = 1;

		if (visible) {
			int i = map.effects[1] == 0 ? 0 : 4;
			map.effects[i] = 192;
			map.effects[i + 1] = 1;
			map.effects[i + 2] = x;
			map.effects[i + 3] = y;

			if (map.effects[9] == 0) {
				map.effects[8] = 224;
				map.effects[9] = 2;
				map.effects[10] = x;
				map.effects[11] = y;
			}

			map.addHitMarker((!ai && source == null) || source.ai ? -n : n, x, y - 5);
		}

		health -= n;
		if (health < 0) {
			health = 0;
			attackTimer = 0;
			fighting = 0;
			stealing = 0;
			return;
		}
		if (!ai) {
			if (chaseTarget == null && !training && !sitting
					&& (animation == ANIM_REGULAR || animation == ANIM_FOOD)) {
				chaseTarget = source;
			}
			return;
		}
		if (source == null || aiState == AI_ATTACK)
			return;

		if (source == map.player) {
			statOpinion -= 15;
			if (guard) {
				map.heat += 25;
				map.heatTimer = TPS >> 1;
			}
		}

		if (inmate) {
			dialog = Game.getSpeechText(Game.TEXT_ATTACKED, rng.nextInt(Game.TEXT_ATTACKED_COUNT));
			dialogTimer = (TPS * 2);
		}
		aiState = AI_RESET;
		chaseTarget = source;
		correctPath = false;
		aiWaitTimer = 0;
	}

	boolean addItem(int item, boolean sound) {
		for (int i = 0; i < 6; ++i) {
			if (inventory[i] == Items.ITEM_NULL) {
				inventory[i] = item;
				if (sound && !ai && !map.pausedOverlay) {
					Sound.playEffect(Sound.SFX_PICKUP);
				}
				return true;
			}
		}
		if (sound && !ai) {
			Sound.playEffect(Sound.SFX_LOSE);
		}
		return false;
	}

	int hasItem(int item) {
		for (int i = 0; i < 6; ++i) {
			if (inventory[i] != Items.ITEM_NULL
					&& (inventory[i] & Items.ITEM_ID_MASK) == item) {
				return i;
			}
		}
		return -1;
	}

	void updateItems() {
		if (!ai) return;
		for (int i = 0; i < 6; ++i) {
			inventory[i] = Items.ITEM_NULL;
		}
		if (inmate) {
			{
				int numItems = rng.nextInt(4);
				for (int i = 0; i < numItems; ++i) {
					int[] items = Game.NPC_CARRY;
					int item = items[1 + NPC.rng.nextInt(items[0])];
					inventory[i] = item | Items.ITEM_DEFAULT_DURABILITY;
				}
			}
			if (rng.nextInt(4) == 0) {
				int[] items = Game.CARRY_WEAPONS;
				int item = items[NPC.rng.nextInt(items.length)];
				weapon = item | Items.ITEM_DEFAULT_DURABILITY;
			} else if (rng.nextInt(3) == 0) {
				weapon = Items.ITEM_NULL;
			}
			{
				int n = Game.BUY.length >> 1;
				for (int i = 0; i < 4; ++i) {
					int j = rng.nextInt(n);
					sell[i << 1] = Game.BUY[j << 1] | Items.ITEM_DEFAULT_DURABILITY;
					// TODO check
					int cost = Game.BUY[(j << 1) | 1];
					if (statOpinion > 50) {
						cost -= (cost * (50 - statOpinion)) / 200;
					} else if (statOpinion < 50) {
						cost += (cost * ((50 - statOpinion))) / 100;
					}
					if (cost < 1) cost = 1;
					sell[(i << 1) | 1] = cost;
				}
			}
			return;
		}
		if (guard) {
			key: {
				int key;
				switch (typedId) {
				case 0:
					key = Items.CELL_KEY | Items.ITEM_DEFAULT_DURABILITY;
					break;
				case 1:
					key = Items.ENTRANCE_KEY | Items.ITEM_DEFAULT_DURABILITY;
					break;
				case 2:
					key = Items.UTILITY_KEY | Items.ITEM_DEFAULT_DURABILITY;
					break;
				case 3:
					key = Items.STAFF_KEY | Items.ITEM_DEFAULT_DURABILITY;
					break;
				case 4:
					key = Items.WORK_KEY | Items.ITEM_DEFAULT_DURABILITY;
					break;
				default:
					break key;
				}
				inventory[0] = key;
			}
			weapon = Items.BATON | Items.ITEM_DEFAULT_DURABILITY;
		}
	}

	private String debugName() {
		if (!LOGGING) return null;
		return (!ai ? "player" : guard ? "guard" : inmate ? "inmate" : "other") + typedId + '(' + id + ')';
	}

	boolean save(DataOutputStream data) throws IOException {
		if (!inmate && !guard) {
			return false;
		}
		data.writeShort(id);

		data.writeUTF(name);
		data.writeInt(bodyId);

		data.writeByte(statStrength);
		data.writeByte(statSpeed);
		data.writeByte(statIntellect);
		data.writeByte(statOpinion);

		data.writeShort(bedX);
		data.writeShort(bedY);

		for (int i = 0; i < 6; ++i) {
			data.writeInt(inventory[i]);
		}
		data.writeInt(outfitItem);
		data.writeInt(weapon);

		if (guard) return true;

		data.writeInt(job);
		return true;
	}

	void load(DataInputStream data) throws IOException {
		name = data.readUTF();
		bodyId = data.readInt();

		statStrength = data.readByte();
		statSpeed = data.readByte();
		statIntellect = data.readByte();
		statOpinion = data.readByte();

		bedX = data.readShort();
		bedY = data.readShort();

		for (int i = 0; i < 6; ++i) {
			inventory[i] = data.readInt();
		}
		outfitItem = data.readInt();
		weapon = data.readInt();

		if (guard) return;

		job = data.readInt();

		// initialization

		xFloat = prevX = x = bedX * TILE_SIZE;
		yFloat = prevY = y = bedY * TILE_SIZE + 2;

		body.setImage(Game.sprites[bodyId], 16, 16);
		body.setFrameSequence(animationSequence);
		body.setRefPixelPosition(8, 8);
		prevOutfitId = outfitId;

		health = statStrength >> 1;
	}

// region Player

	NPC carry;

	boolean inCabinet, animatingInCabinet;

	void tickPlayer(int tick) {
		if (statStrength < 10) {
			statStrength = 10;
		}
		if (fighting != 0) --fighting;
		if (stealing != 0) --stealing;
		if (map.lockdown) {
			map.heat = 100;
		} else if (map.heat != 0) {
			// lose heat
			if (map.heat > 100) map.heat = 100;
			if (tick % (TPS * 3) == 0) {
				map.heat--;
			}
		}
		int maxHealth = statStrength >> 1;
		if (health <= 0 && animation != ANIM_STUNNED) {
			// defeated
			map.heat = 0;
			map.animateHeat = 0;
			animation = ANIM_STUNNED;
			chaseTarget = null;
			map.action = ACT_NONE;
			map.progress = 0;
			animationTimer = 0;

			if (map.lockdown) {
				map.lockdown = false;
				if (!map.sendToSolitary) {
					map.note = NOTE_SOLITARY;
					map.solitaryReason = REASON_LOCKDOWN;
				}
			}
			if (sitting) {
				int seat = map.getSeatIndex(map.canteenSeatsPositions, (x + 7) / TILE_SIZE, (y + 7) / TILE_SIZE);
				if (seat != -1) {
					map.canteenSeatsPositions[seat + 1] = -1;
				}
				sitting = false;
			}
			if (gymObjectIdx != -1 && gymObject == Objects.TRAINING_WEIGHT) {
				int idx = gymObjectIdx;
				map.objects[LAYER_GROUND][idx + 2] = (short) (12 | (map.objects[LAYER_GROUND][idx + 2] & 0xFF00));
				gymObjectIdx = -1;
			}
			if (training) {
				int seat = map.getSeatIndex(map.gymPositions, (x + 7) / TILE_SIZE, (y + 7) / TILE_SIZE);
				if (seat != -1) {
					map.gymPositions[seat + 1] = -1;
				}
				training = false;
			}
			respawnPlayer();
			return;
		} else if (health > maxHealth) {
			// limit health
			health = maxHealth;
		} else if (health < maxHealth && health >= 0) {
			// restore health
			if ((animation == ANIM_LYING && tick % TPS == 0)
					|| (tick % (TPS * 3) == 0)) {
				health++;
//				if (map.fatigue == 0) map.addHitMarker(-106, x + 5, y - 5);
			}
		}
		if (map.fatigue != 0) {
			// restore fatigue
			if (tick % TPS == 0) {
				marker: {
					if (sitting) {
						map.fatigue -= animation == ANIM_FOOD ? 6 : (3 - rng.nextInt(2));
					} else if (lastShower != -1) {
						map.fatigue -= 4;
					} else if (animation == ANIM_LYING) {
						map.fatigue -= 2;
					} else break marker;
					map.addHitMarker(-107, x + 6, y - 6);
				}
				if (tick % (TPS * 5) == 0) {
					map.fatigue--;
				}
				if (map.fatigue < 0) map.fatigue = 0;
			}
		}

		if (chaseTarget != null && chaseTarget.health <= 0) {
			chaseTarget = null;
		}

		// limit stats
		if (statStrength > 100)
			statStrength = 100;
		if (statSpeed > 100)
			statSpeed = 100;
		if (statIntellect > 100)
			statIntellect = 100;

		if ((tick & 3) == 0 && map.heat < 99 && getCollision(8, 8, true) == COLL_DETECTOR) {
			boolean hasContraband = false;
			int pouch = -1;
			for (int i = 0; i < 6; ++i) {
				int item = inventory[i] & Items.ITEM_ID_MASK;
				if (inventory[i] != Items.ITEM_NULL && Game.isIllegal(item)) {
					if (item == Items.CONTRABAND_POUCH || item == Items.DURABLE_CONTRABAND_POUCH) {
						pouch = i;
					}
					hasContraband = true;
				}
			}

			if (hasContraband) {
				if (pouch != -1) {
					map.usedContrabandPouch = pouch;
				} else {
					// TODO animate detector object
					map.heat = 100;
					map.animateHeat = TPS >> 1;
					Sound.playEffect(Sound.SFX_HP);
				}
			}
		} else if (map.usedContrabandPouch != -1) {
			// reduce pouch durability
			reduceDurability(map.usedContrabandPouch);
			map.animateItem = map.usedContrabandPouch;
			map.usedContrabandPouch = -1;
		}

		if ((tick & 3) == 0) {
			boolean[] inZones = map.inZones;
			int[] zones = map.zones;
			for (int i = 1; i <= COUNT_ZONES; ++i) {
				int idx = (i - 1) << 2;
				inZones[i] = x >= zones[idx] && x <= zones[idx + 2] && y >= zones[idx + 1] && y <= zones[idx + 3];
			}
		}

		if (layer == LAYER_GROUND && (outfitItem & Items.ITEM_ID_MASK) != Items.GUARD_OUTFIT && (tick & 15) == 0) {
			// attendance
			int schedule = map.routine;
			switch (schedule) {
			case SC_MORNING_ROLLCALL:
			case SC_AFTERNOON_ROLLCALL:
			case SC_EVENING_ROLLCALL:
				if (!map.playerWasOnRollcall && map.inZones[ZONE_ROLLCALL]) {
					if (map.routineHeatCooldown < 0) map.routineHeatCooldown = TPS;
					map.playerWasOnRollcall = true;
				}
				break;
			case SC_BREAKFAST:
			case SC_EVENING_MEAL:
				if (!map.playerWasOnMeal && map.inZones[ZONE_CANTEEN]) {
					if (map.routineHeatCooldown < 0) map.routineHeatCooldown = TPS;
					map.playerWasOnMeal = true;
				}
				break;
			case SC_EXERCISE_PERIOD:
				if (!map.playerWasOnExcercise && map.inZones[ZONE_GYM]) {
					if (map.routineHeatCooldown < 0) map.routineHeatCooldown = TPS;
					map.playerWasOnExcercise = true;
				}
				break;
			case SC_SHOWER_BLOCK:
				if (!map.playerWasOnShowers && map.inZones[ZONE_SHOWER]) {
					if (map.routineHeatCooldown < 0) map.routineHeatCooldown = TPS;
					map.playerWasOnShowers = true;
				}
				break;
			}
		}

		// snipers
		if (map.hasSnipers && (tick & 31) == 0 && health > 0 && !map.entranceOpen
				&& (map.time >= 6 * 60 && map.time < 23 * 60)
				&& (layer == LAYER_ROOF || (layer == LAYER_GROUND && getCollision(x, y, true) == COLL_NONE
				&& !Game.isFloor(map.tiles[LAYER_GROUND][(x / TILE_SIZE) + ((y + 5) / TILE_SIZE) * map.width])))) {
			if (map.heat >= 90 || ((layer == LAYER_ROOF || map.mapType == MAP_TYPE_INSIDE_ONLY
					|| (map.mapType == MAP_TYPE_INSIDE && !map.inZones[ZONE_SAFE1] && !map.inZones[ZONE_SAFE2] && (map.time < 10 * 60 || map.time > 22 * 60)))
					&& outfitId != Textures.OUTFIT_GUARD)
					|| map.action == ACT_CHIPPING || map.action == ACT_DIGGING || map.action == ACT_CUTTING) {
				if (map.heat < 99) {
					map.heat = 99;
					map.animateHeat = TPS >> 1;
				}
				if ((tick & 127) == 0 && carry == null) {
					damage(null, 20);
					Sound.playEffect(Constants.SFX_SHOOT);
				}
			} else if (map.heatTimer == 0 && outfitId == Textures.OUTFIT_GUARD) {
				map.heat += 3;
				map.heatTimer = TPS;
				map.animateHeat = TPS >> 1;
			}
		}

		if (layer == LAYER_UNDERGROUND && (tick & 31) == 0) {
			if (hasItem(Items.FLASHLIGHT) != -1) {
				map.undergroundLightSize = 3;
			} else if (hasItem(Items.CANDLE) != -1) {
				map.undergroundLightSize = 2;
			} else {
				map.undergroundLightSize = 1;
			}
		}

		if (animateToX == -1 || animateToY == -1) {
			int actions = map.debugFreecam ? 0 : map.keyStates;
			if (inCabinet) {
				// leave cabinet
				if ((actions & GameCanvas.DOWN_PRESSED) != 0) {
					inCabinet = false;
					animateToX = x;
					animateToY = y + TILE_SIZE;
				}
			} else if (sitting) {
				canClimb = false;
				if ((actions & GameCanvas.UP_PRESSED) != 0 && !checkCollision(5, -1)) {
					sitting = false;
					animateToX = x;
					animateToY = y - TILE_SIZE;
					direction = NPC.DIR_UP;
				} else if ((actions & GameCanvas.DOWN_PRESSED) != 0 && !checkCollision(5, 16)) {
					sitting = false;
					animateToX = x;
					animateToY = y + TILE_SIZE;
					direction = NPC.DIR_DOWN;
				} else if ((actions & GameCanvas.LEFT_PRESSED) != 0 && !checkCollision(-1, 5)) {
					sitting = false;
					animateToX = x - TILE_SIZE;
					animateToY = y;
					direction = NPC.DIR_LEFT;
				} else if ((actions & GameCanvas.RIGHT_PRESSED) != 0 && !checkCollision(16, 5)) {
					sitting = false;
					animateToX = x + TILE_SIZE;
					animateToY = y;
					direction = NPC.DIR_RIGHT;
				}
				if (!sitting) {
					// leave seat
					int seat = map.getSeatIndex(map.canteenSeatsPositions, (x + 7) / TILE_SIZE, (y + 7) / TILE_SIZE);
					if (seat != -1) {
						map.canteenSeatsPositions[seat + 1] = -1;
					}
				}
			} else if (training) {
				canClimb = false;
				boolean treadmill = direction == DIR_RIGHT;
				if (treadmill) {
					// hack for exiting treadmill, fixes softlock in wall
					x += 4;
					y += 4;
				}
				if ((actions & GameCanvas.UP_PRESSED) != 0 && !checkCollision(5, -1)) {
					training = false;
					animateToX = x;
					animateToY = y - TILE_SIZE;
					direction = NPC.DIR_UP;
				} else if ((actions & GameCanvas.DOWN_PRESSED) != 0 && !checkCollision(5, 16)) {
					training = false;
					animateToX = x;
					animateToY = y + TILE_SIZE;
					direction = NPC.DIR_DOWN;
				} else if ((actions & GameCanvas.LEFT_PRESSED) != 0 && !checkCollision(-1, 5)) {
					training = false;
					animateToX = x - TILE_SIZE;
					animateToY = y;
					direction = NPC.DIR_LEFT;
				} else if ((actions & GameCanvas.RIGHT_PRESSED) != 0 && !checkCollision(16, 5)) {
					training = false;
					animateToX = x + TILE_SIZE;
					animateToY = y;
					direction = NPC.DIR_RIGHT;
				}
				if (treadmill) {
					// restore
					x -= 4;
					y -= 4;
				}
				if (!training) {
					// leave training
					if (gymObjectIdx != -1 && gymObject == Objects.TRAINING_WEIGHT) {
						int idx = gymObjectIdx;
						map.objects[LAYER_GROUND][idx + 2] = (short) (12 | (map.objects[LAYER_GROUND][idx + 2] & 0xFF00));
						gymObjectIdx = -1;
					}
					int seat = map.getSeatIndex(map.gymPositions, (x + 7) / TILE_SIZE, (y + 7) / TILE_SIZE);
					if (seat != -1) {
						map.gymPositions[seat + 1] = -1;
					}
					animation = ANIM_REGULAR;
				} else if (map.trainingTimer != 0) {
					final int t = (40 * TPS) / 30;
					if (gymObject == Objects.TRAINING_WEIGHT) {
						if (map.trainingTimer >= t && !map.trainingBlocked) {
							map.trainingBlocked = true;
							map.fatigue += 5;
							if (++map.trainingRepeats % 2 == 0) {
								statStrength++;
								map.addHitMarker(-101, x + 1, y - 6);
							}
							Sound.playEffect(SFX_THROW);
						}
						map.trainingTimer--;
					} else if (gymObject == Objects.TRAINING_TREADMILL) {
						if (map.trainingTimer > t - 2 && map.trainingCooldown == 0) {
							map.trainingCooldown = t;
							map.fatigue += 3;
							if (++map.trainingRepeats % 3 == 0) {
								statSpeed++;
								map.addHitMarker(-103, x + 1, y - 6);
							}
						}
						if ((tick & 1) == 0) map.trainingTimer--;
					}
					if (map.trainingTimer > t) {
						map.trainingTimer = t;
					}
					if (map.trainingCooldown > 0) {
						map.trainingCooldown--;
					}
				} else {
					map.trainingBlocked = false;
				}
			} else if (map.action != ACT_NONE) {
				int x = map.actionTargetX;
				int y = map.actionTargetY;
				if ((actions & (GameCanvas.UP_PRESSED | GameCanvas.DOWN_PRESSED | GameCanvas.LEFT_PRESSED | GameCanvas.RIGHT_PRESSED)) != 0) {
					// cancel
					map.action = ACT_NONE;
					map.progress = 0;
				} else if (++map.progress == TPS * 2) {
					// finished
					switch (map.action) {
					case ACT_READING:
						Sound.playEffect(Constants.SFX_CLOSE);
						statIntellect++;
						map.addHitMarker(-102, this.x + 1, this.y - 6);
						break;
					case ACT_CLEANING: {
						int idx = map.getObjectIdxAt(x, y, layer);
						map.updateDirt(idx == map.dirt[2] ? 0 : 1);
						map.fatigue += 5;
						if (map.routine == SC_WORK_PERIOD && (job == JOB_GARDENING || job == JOB_JANITOR)
							&& jobQuota < MAX_JOB_QUOTA) {
							if ((jobQuota += (MAX_JOB_QUOTA / 5)) >= MAX_JOB_QUOTA) {
								Sound.playEffect(Sound.SFX_HP);
								jobQuota = MAX_JOB_QUOTA;
								map.money += map.map == MAP_PERKS ? 30 : 20;
							}
						}
						break;
					}
					case ACT_SEARCHING: {
						map.openContainer(map.getObjectIdxAt(x, y, layer));
						break;
					}
					case ACT_CHIPPING: {
						int p = map.getBreakProgress(x, y, layer);
						boolean stone = false;
						if (p >= 120) {
							stone = true;
							p -= 120;
						}
						switch (map.actionParam) {
						case Items.STURDY_PICKAXE:
						case Items.MULTITOOL:
							p += 20;
							break;
						case Items.LIGHTWEIGHT_PICKAXE:
							p += 16;
							break;
						case Items.FLIMSY_PICKAXE:
						case Items.POWERED_SCREWDRIVER:
							p += 12;
							break;
						case Items.STURDY_SHOVEL:
						case Items.SCREWDRIVER:
						case Items.CROWBAR:
						case Items.LIGHTWEIGHT_SHOVEL:
						case Items.FLIMSY_SHOVEL:
							p += 8;
							break;
						case Items.PLASTIC_FORK:
							p += 4;
							break;
						}
						if (p >= 100) {
							if (stone) {
								map.setBreakProgress(x, y, layer, 100);
								map.solid[layer][y * map.width + x] = COLL_NONE;
							} else {
								map.breakWall(x, y, layer);
								addItem(Items.WALL_BLOCK, false);
							}
						} else {
							map.setBreakProgress(x, y, layer, stone ? p + 120 : p);
						}
						map.fatigue += 5;
						break;
					}
					case ACT_DIGGING: {
						int p;
						int layer = this.layer;
						if (layer == LAYER_UNDERGROUND && map.tiles[layer][y * map.width + x] == 100) {
							p = map.getBreakProgress(x, y, layer = LAYER_GROUND);
						} else {
							p = map.getBreakProgress(x, y, layer);
						}
						switch (map.actionParam) {
						case Items.STURDY_SHOVEL:
						case Items.MULTITOOL:
							p += 20;
							break;
						case Items.STURDY_PICKAXE:
						case Items.LIGHTWEIGHT_SHOVEL:
							p += 16;
							break;
						case Items.TROWEL:
						case Items.FLIMSY_SHOVEL:
						case Items.LIGHTWEIGHT_PICKAXE:
							p += 12;
							break;
						case Items.FLIMSY_PICKAXE:
							p += 8;
							break;
						case Items.PLASTIC_SPOON:
							p += 4;
							break;
						}
						if (p >= 100) {
							if (layer == LAYER_GROUND) {
								map.setBreakProgress(x, y, layer, 100);
								map.setBreakProgress(x, y, LAYER_UNDERGROUND, 100);
								map.tiles[LAYER_UNDERGROUND][y * map.width + x] = 100;
								map.solid[LAYER_UNDERGROUND][y * map.width + x] = COLL_NONE;
							} else {
								if (rng.nextInt(3) == 0) {
									map.setBreakProgress(x, y, layer, 120 + 50);
								} else {
									map.setBreakProgress(x, y, layer, 100);
									map.solid[layer][y * map.width + x] = COLL_NONE;
								}
								map.tiles[layer][y * map.width + x] = 100;
//								if (USE_TILED_LAYER) {
//									map.tiledLayer[layer].setCell(x, y, 0);
//								}
							}
							addItem(map.map == MAP_SANPANCHO ? Items.SAND : Items.DIRT, false);
						} else {
							map.setBreakProgress(x, y, layer, p);
						}
						map.fatigue += 5;
						break;
					}
					case ACT_CUTTING: {
						int p = map.getBreakProgress(x, y, layer);
						switch (map.actionParam) {
						case Items.STURDY_CUTTERS:
							p += 20;
							break;
						case Items.LIGHTWEIGHT_CUTTERS:
							p += 16;
							break;
						case Items.FLIMSY_CUTTERS:
						case Items.CUTTING_FLOSS:
							p += 12;
							break;
						case Items.FILE:
							p += 8;
							break;
						case Items.PLASTIC_KNIFE:
							p += 4;
							break;
						}
						if (p >= 100) {
							map.breakWall(x, y, layer);
						} else {
							map.setBreakProgress(x, y, layer, p);
						}
						map.fatigue += 5;
						break;
					}
					case ACT_UNSCREWING: {
						int p = map.getBreakProgress(x, y, LAYER_VENT);
//						switch (map.actionParam) {
//						case Items.POWERED_SCREWDRIVER:
//							p += 20;
//							break;
//						case Items.SCREWDRIVER:
//							p += 12;
//							break;
//						}
						p += map.actionParam;
						if (p >= 100) {
							map.breakWall(x, y, LAYER_VENT);
							addItem(Items.VENT_COVER | Items.ITEM_DEFAULT_DURABILITY, false);
						} else {
							map.setBreakProgress(x, y, LAYER_VENT, p);
						}
						map.fatigue += 5;
						break;
					}
					case ACT_CUTTING_VENT: {
						int p = map.getBreakProgress(x, y, LAYER_VENT);
						switch (map.actionParam) {
						case Items.STURDY_CUTTERS:
							p += 20;
							break;
						case Items.LIGHTWEIGHT_CUTTERS:
							p += 16;
							break;
						case Items.FLIMSY_CUTTERS:
						case Items.CUTTING_FLOSS:
							p += 12;
							break;
						case Items.FILE:
							p += 8;
							break;
						case Items.PLASTIC_KNIFE:
							p += 4;
							break;
						}
						if (p >= 100) {
							map.breakWall(x, y, LAYER_VENT);
						} else {
							map.setBreakProgress(x, y, LAYER_VENT, p);
						}
						map.fatigue += 5;
						break;
					}
					}

					map.action = ACT_NONE;
					map.progress = 0;
				} else if (map.action != ACT_READING && map.action != ACT_SEARCHING && map.progress % (TPS / 2) == 1) {
					Sound.playEffect(Constants.SFX_OPEN);
					switch (map.action) {
					case ACT_DIGGING:
						map.effects[4] = 240;
						map.effects[5] = 2;
						map.effects[6] = map.actionTargetX * TILE_SIZE;
						map.effects[7] = map.actionTargetY * TILE_SIZE;
					case ACT_CHIPPING:
					case ACT_CUTTING:
						map.effects[0] = 208;
						map.effects[1] = 2;
						map.effects[2] = map.actionTargetX * TILE_SIZE;
						map.effects[3] = map.actionTargetY * TILE_SIZE;
						break;
					}
				}
			} else if (animation == NPC.ANIM_REGULAR || animation == NPC.ANIM_FOOD) {
				// movement
				canClimb = carry == null && map.carryingObject == -1;
				climb = false;

				if ((actions & GameCanvas.UP_PRESSED) != 0
						&& !checkCollision(2, 4) && !checkCollision(15 - 2, 4)) {
					if (checkCollision(2, 5 - PLAYER_SPEED) || checkCollision(15 - 2, 5 - PLAYER_SPEED)) {
						y -= Math.min(PLAYER_SPEED, (y + 5) % TILE_SIZE);
					} else {
						y -= PLAYER_SPEED;
					}
					direction = NPC.DIR_UP;
				} else if ((actions & GameCanvas.DOWN_PRESSED) != 0) {
					if (!checkCollision(2, 16) && !checkCollision(15 - 2, 16)) {
						if (checkCollision(2, 16 + PLAYER_SPEED) || checkCollision(15 - 2, 16 + PLAYER_SPEED)) {
							y += Math.min(PLAYER_SPEED, TILE_SIZE - (y % TILE_SIZE));
						} else {
							y += PLAYER_SPEED;
						}
					}
					direction = NPC.DIR_DOWN;
				} else if ((actions & GameCanvas.UP_PRESSED) != 0) {
					direction = NPC.DIR_UP;
				}

				if ((actions & GameCanvas.LEFT_PRESSED) != 0
						&& !checkCollision(-1, 5 + 2) && !checkCollision(-1, 15 - 2)) {
					if (checkCollision(-1 - PLAYER_SPEED, 5 + 2) || checkCollision(-1 - PLAYER_SPEED, 15 - 2)) {
						x -= Math.min(PLAYER_SPEED, x % TILE_SIZE);
					} else {
						x -= PLAYER_SPEED;
					}
					direction = NPC.DIR_LEFT;
				} else if ((actions & GameCanvas.RIGHT_PRESSED) != 0) {
					if (!checkCollision(16, 5 + 2) && !checkCollision(16, 15 - 2)) {
						if (checkCollision(16 + PLAYER_SPEED, 5 + 2) || checkCollision(16 + PLAYER_SPEED, 15 - 2)) {
							x += Math.min(PLAYER_SPEED, TILE_SIZE - (x % TILE_SIZE));
						} else {
							x += PLAYER_SPEED;
						}
					}
					direction = NPC.DIR_RIGHT;
				} else if ((actions & GameCanvas.LEFT_PRESSED) != 0) {
					direction = NPC.DIR_LEFT;
				}
				if (climb && canClimb && !climbed) {
					climbed = true;
				}

				xFloat = x;
				yFloat = y;

				if (map.firePressed) {
					playerFire();
					map.updateInteractFocus = true;
				}
				if (map.softPressed) {
					map.softPressed = false;
					playerLsk();
					map.updateInteractFocus = true;
				}
			} else if (animation == ANIM_LYING) {
				// get up from bed
				if ((actions & GameCanvas.LEFT_PRESSED) != 0) {
					if (!checkCollision(-1, 5)) {
						animation = ANIM_REGULAR;
						animateToX = x - TILE_SIZE;
						animateToY = y;
						direction = NPC.DIR_LEFT;
					}
				} else if ((actions & GameCanvas.RIGHT_PRESSED) != 0) {
					if (!checkCollision(16, 5)) {
						animation = ANIM_REGULAR;
						animateToX = x + TILE_SIZE;
						animateToY = y;
						direction = NPC.DIR_RIGHT;
					}
				}
			}
			wasTryingToMove = (actions & (GameCanvas.UP_PRESSED | GameCanvas.DOWN_PRESSED | GameCanvas.LEFT_PRESSED | GameCanvas.RIGHT_PRESSED)) != 0;
			if (wasTryingToMove) map.updateInteractFocus = true;
		}

		int item;
		if (climbed || layer != LAYER_GROUND
				|| (map.selectedInventory != -1
				&& (item = (inventory[map.selectedInventory] & Items.ITEM_ID_MASK)) != Items.CUP_OF_MOLTEN_CHOCOLATE
				&& item != Items.LENGTH_OF_ROPE
				&& item != Items.ROLL_OF_DUCT_TAPE)) {
			map.interactNPC = null;
		} else if ((tick & 3) == 0 || wasTryingToMove) {
			map.interactNPC = getInteractNPC();
		}

		if (x < 0 || y < 0 || x > map.width * TILE_SIZE - TILE_SIZE || y > map.height * TILE_SIZE - TILE_SIZE) {
			map.paused = true;
			Sound.stopEffect();
			Sound.stopMusic();
			map.fadeOut = map.viewWidth >> 1;
		}

		x = Math.min(Math.max(x, 0), map.width * TILE_SIZE - TILE_SIZE);
		y = Math.min(Math.max(y, 0), map.height * TILE_SIZE - TILE_SIZE);

		if (carry != null) {
			carry.xFloat = carry.x = x;
			carry.yFloat = carry.y = y;
		}

		if (map.firePressed) {
			map.firePressed = false;
		}
		if (map.softPressed) {
			map.softPressed = false;
		}
	}

	private void playerFire() {
		if (climbed) {
			// vents
			int slot = map.selectedInventory;
			int item = slot != -1 && inventory[slot] != Items.ITEM_NULL ?
					inventory[slot] & Items.ITEM_ID_MASK : -1;
			if (slot != -1) {
				map.lastSelectedInventory = map.selectedInventory;
				map.selectedInventory = -1;
			}

			int idx = getNearbyDirtOrVent(false);
			if (idx != -1) {
				int x = map.objects[LAYER_VENT][idx + 3];
				int y = map.objects[LAYER_VENT][idx + 4];
				int p = map.getBreakProgress(x, y, LAYER_VENT);

				switch (item) {
				case Items.SCREWDRIVER:
				case Items.POWERED_SCREWDRIVER:
				case Items.PLASTIC_KNIFE:
				case Items.STURDY_CUTTERS:
				case Items.FLIMSY_CUTTERS:
				case Items.LIGHTWEIGHT_CUTTERS:
				case Items.CUTTING_FLOSS:
				case Items.FILE:
					if (p == 100) break;
					if (checkInventoryFull()) break;
					if (checkFatigued()) break;
					reduceDurability(slot);

					moveTowards(x * TILE_SIZE, y * TILE_SIZE, 0);
					if (item == Items.SCREWDRIVER || item == Items.POWERED_SCREWDRIVER) {
						map.action = ACT_UNSCREWING;
						map.actionParam = item == Items.SCREWDRIVER ? 24 : 40;
					} else {
						map.action = ACT_CUTTING_VENT;
						map.actionParam = item;
					}
					map.actionTargetX = x;
					map.actionTargetY = y;
					map.progress = 0;
					break;
				case Items.VENT_COVER:
				case Items.FAKE_VENT_COVER:
					if (p == 101) break;
					// put
					if (p == 100) {
						inventory[slot] = Items.ITEM_NULL;
						if (item == Items.FAKE_VENT_COVER) {
							map.setBreakProgress(x, y, LAYER_VENT, 101);
							map.objects[LAYER_VENT][idx + 2] = (short) (82 | (1 << 8) | (1 << 10));
						} else {
							map.setBreakProgress(x, y, LAYER_VENT, 95);
							map.objects[LAYER_VENT][idx + 2] = (short) (80 | (1 << 8) | (1 << 10));
						}
					}
					break;
				}
			}
			return;
		}

		if (carry != null) {
			int x = (this.x + 7) / TILE_SIZE;
			int y = (this.y + 7) / TILE_SIZE;
			if (map.solid[layer][x + y * map.width] != COLL_NONE) {
				Sound.playEffect(Sound.SFX_LOSE);
			} else {
				Sound.playEffect(Sound.SFX_THROW);
				carry.xFloat = carry.x = x * TILE_SIZE;
				carry.yFloat = carry.y = y * TILE_SIZE;
				carry.carried = false;
				carry = null;
			}
			return;
		}

		int slot = map.selectedInventory;
		int item = slot != -1 && inventory[slot] != Items.ITEM_NULL ?
				inventory[slot] & Items.ITEM_ID_MASK : -1;
		int itemOwner = -1;
		if (item != -1) {
			itemOwner = (inventory[slot] & Items.ITEM_OWNER_MASK) >> Items.ITEM_OWNER_SHIFT;
		}
		if (slot != -1) {
			map.lastSelectedInventory = map.selectedInventory;
			map.selectedInventory = -1;
		}

		if (item == Items.HOE || item == Items.MOP || item == Items.BROOM) {
			int idx = getNearbyDirtOrVent(true);
			if (idx != -1) {
				int obj = map.objects[layer][idx + 1];
				if ((obj == Objects.OUTSIDE_DIRT && item == Items.HOE)
						|| (obj == Objects.FLOOR_DIRT && item != Items.HOE)) {
					int x = map.objects[layer][idx + 3];
					int y = map.objects[layer][idx + 4];
					if (checkFatigued()) return;
					moveTowards(x * TILE_SIZE, y * TILE_SIZE, 0);
					map.action = ACT_CLEANING;
					map.actionTargetX = x;
					map.actionTargetY = y;
					map.progress = 0;
					return;
				}
			}
			return;
		}
		int x, y;
		switch (direction) {
		case DIR_RIGHT:
			x = 17;
			y = 8;
			break;
		case DIR_UP:
			x = 8;
			y = 3;
			break;
		case DIR_LEFT:
			x = -2;
			y = 8;
			break;
		case DIR_DOWN:
			x = 8;
			y = 17;
			break;
		default:
			return;
		}

		byte b = getCollision(x, y, true);
		x = (this.x + x) / TILE_SIZE;
		y = (this.y + y) / TILE_SIZE;

		if (b == COLL_SOLID_INTERACT || b == COLL_CHEST) {
			int idx = map.getObjectIdxAt(x, y, layer);
			int obj = map.objects[layer][idx + 1];
			switch (obj) {
			case Objects.PLAYER_BED:
				if (map.bedDummyPlaced) {
					if (!addItem(Items.BED_DUMMY | Items.ITEM_DEFAULT_DURABILITY, true)) return;
					map.bedDummyPlaced = false;
					return;
				}
				if (item == Items.BED_DUMMY) {
					map.bedDummyPlaced = true;
					inventory[slot] = Items.ITEM_NULL;
					Sound.playEffect(SFX_THROW);
					return;
				}
				xFloat = this.x = bedX * TILE_SIZE;
				yFloat = this.y = bedY * TILE_SIZE + 2;
				animation = ANIM_LYING;
				if (map.routine == SC_LIGHTSOUT && (map.time < 5 * 60 || map.time >= 20 * 60)) {
					map.saveDialog = true;
					Sound.playEffect(SFX_OPEN);
				}
				break;
			case Objects.MEDICAL_BED:
			case Objects.SUN_LOUNGER:
				if (item != -1) return;

				xFloat = this.x = map.objects[layer][idx + 3] * TILE_SIZE;
				yFloat = this.y = (map.objects[layer][idx + 4] - 1) * TILE_SIZE + 2;
				animation = ANIM_LYING;
				return;

			case Objects.JOB_METAL_TOOLS:
				if (item == Items.SHEET_OF_METAL) {
					Sound.playEffect(Sound.SFX_RUMBLE);
					// TODO animate
					inventory[slot] = Items.LICENSE_PLATE;
					return;
				}
				break;
			case Objects.WASHING_MACHINE:
				if (item == Items.DIRTY_INMATE_OUTFIT || item == Items.DIRTY_GUARD_OUTFIT) {
					// TODO
					Sound.playEffect(Sound.SFX_BUY);
					inventory[slot] = item == Items.DIRTY_INMATE_OUTFIT ?
							Items.INMATE_OUTFIT : Items.GUARD_OUTFIT;
					return;
				}
				break;
			case Objects.OVEN:
				if (item == Items.UNCOOKED_FOOD || item == Items.UNCOOKED_BURRITO) {
					// TODO
					Sound.playEffect(Sound.SFX_BUY);
					inventory[slot] = item == Items.UNCOOKED_FOOD ?
							Items.COOKED_FOOD : Items.BURRITO;
					return;
				}
				break;

			case Objects.JOB_DELIVERIES_RED_BOX:
			case Objects.JOB_DELIVERIES_BLUE_BOX:
				if ((item == Items.PACKAGE_A && obj == Objects.JOB_DELIVERIES_BLUE_BOX)
						|| (item == Items.PACKAGE_B && obj == Objects.JOB_DELIVERIES_RED_BOX)) {
					inventory[slot] = Items.ITEM_NULL;
					if (jobQuota < MAX_JOB_QUOTA && job == JOB_DELIVERIES
							&& map.routine == SC_WORK_PERIOD) {
						if ((jobQuota += (MAX_JOB_QUOTA / 20)) >= MAX_JOB_QUOTA) {
							Sound.playEffect(Sound.SFX_HP);
							jobQuota = MAX_JOB_QUOTA;
							map.money += 55;
						} else {
							Sound.playEffect(Sound.SFX_BUY);
						}
					}
					return;
				}
				break;
			case Objects.JOB_CLEAN_LAUNDRY:
				// put clean laundry
				if (item == Items.INMATE_OUTFIT || item == Items.GUARD_OUTFIT) {
					inventory[slot] = Items.ITEM_NULL;
					if (jobQuota < MAX_JOB_QUOTA && job == JOB_LAUNDRY
							&& map.routine == SC_WORK_PERIOD) {
						if ((jobQuota += (MAX_JOB_QUOTA / 10)) >= MAX_JOB_QUOTA) {
							Sound.playEffect(Sound.SFX_HP);
							jobQuota = MAX_JOB_QUOTA;
							map.money += map.map == MAP_PERKS ? 40 : 30;
						} else {
							Sound.playEffect(Sound.SFX_BUY);
						}
					}
					return;
				}
				break;
			case Objects.JOB_PREPARED_METAL:
				if (item == Items.LICENSE_PLATE) {
					inventory[slot] = Items.ITEM_NULL;
					if (jobQuota < MAX_JOB_QUOTA && job == JOB_METALSHOP
							&& map.routine == SC_WORK_PERIOD) {
						if ((jobQuota += (MAX_JOB_QUOTA / 20)) >= MAX_JOB_QUOTA) {
							Sound.playEffect(Sound.SFX_HP);
							jobQuota = MAX_JOB_QUOTA;
							map.money += 70;
						} else {
							Sound.playEffect(Sound.SFX_BUY);
						}
					}
					return;
				}
				break;
			case Objects.JOB_PREPARED_WOOD:
				if (item == Items.UNVARNISHED_CHAIR) {
					inventory[slot] = Items.ITEM_NULL;
					if (jobQuota < MAX_JOB_QUOTA && job == JOB_WOODSHOP
							&& map.routine == SC_WORK_PERIOD) {
						if ((jobQuota += (MAX_JOB_QUOTA / 10)) >= MAX_JOB_QUOTA) {
							Sound.playEffect(Sound.SFX_HP);
							jobQuota = MAX_JOB_QUOTA;
							map.money += 45;
						} else {
							Sound.playEffect(Sound.SFX_BUY);
						}
					}
					return;
				}
				break;
			case Objects.JOB_CLOTHING_STORAGE:
				if (item == Items.HAT || item == Items.VEST
						|| item == Items.UNDERPANTS || item == Items.SHORTS) {
					inventory[slot] = Items.ITEM_NULL;
					if (jobQuota < MAX_JOB_QUOTA && job == JOB_TAILOR
							&& map.routine == SC_WORK_PERIOD) {
						if ((jobQuota += (MAX_JOB_QUOTA / 10)) >= MAX_JOB_QUOTA) {
							Sound.playEffect(Sound.SFX_HP);
							jobQuota = MAX_JOB_QUOTA;
							map.money += 25;
						} else {
							Sound.playEffect(Sound.SFX_BUY);
						}
					}
					return;
				}
				break;
			}
		}

		if (item != -1) {
			if (map.interactNPC != null) {
				NPC npc = map.interactNPC;
				if (!npc.guard && !npc.inmate) return;

				if (item == Items.CUP_OF_MOLTEN_CHOCOLATE) {
					if (npc.health <= 0) return;

					int dx = npc.x - this.x;
					int dy = npc.y - this.y;
					int d = dx * dx + dy * dy;
					if (d < TILE_SIZE * TILE_SIZE) {
						int i = map.effects[1] == 0 ? 0 : 4;
						map.effects[i] = 195;
						map.effects[i + 1] = 1;
						map.effects[i + 2] = x;
						map.effects[i + 3] = y;

						npc.health = 0;
						npc.statOpinion = 0;
						fighting = TPS >> 2;
						inventory[slot] = Items.ITEM_NULL;
						Sound.playEffect(Constants.SFX_ENHIT);
					}
					return;
				}

				if (layer == LAYER_GROUND && (item == Items.ROLL_OF_DUCT_TAPE || item == Items.LENGTH_OF_ROPE)) {
					if (npc.health > 0) return;
					// tie up downed npc

					// TODO should it have timer?
					npc.animation = ANIM_TIED;
					inventory[slot] = Items.ITEM_NULL;
					return;
				}
			}

			byte t = map.tiles[layer][y * map.width + x];
			if (b == COLL_SOLID || b == COLL_SOLID_TRANSPARENT || b == COLL_NOT_SOLID_INTERACT) {
				int objIdx = -1;
				if (layer == LAYER_VENT && map.objects[LAYER_VENT] != null) {
					objIdx = map.getObjectIdxAt(x, y, layer);
					short obj = map.objects[LAYER_VENT][objIdx + 1];
					if (obj == Objects.VENT_SLATS) {
						t = -1;
					} else if (obj == Objects.VENT) {
						t = -2;
					}
				}
				int p = map.getBreakProgress(x, y, layer);
				if (p != 100) {
					if (t == 21 || t == 25 || (t == 100 && layer == LAYER_UNDERGROUND && p >= 120)) {
						// walls
						chip: {
							switch (item) {
							case Items.STURDY_PICKAXE:
							case Items.MULTITOOL:
							case Items.LIGHTWEIGHT_PICKAXE:
							case Items.FLIMSY_PICKAXE:
							case Items.POWERED_SCREWDRIVER:
							case Items.STURDY_SHOVEL:
							case Items.SCREWDRIVER:
							case Items.CROWBAR:
							case Items.LIGHTWEIGHT_SHOVEL:
							case Items.FLIMSY_SHOVEL:
							case Items.PLASTIC_FORK:
								if (checkFatigued() || checkInventoryFull()) return;
								reduceDurability(slot);
								break;
							default:
								break chip;
							}
							moveTowards(x * TILE_SIZE, y * TILE_SIZE, 0);
							map.action = ACT_CHIPPING;
							map.actionParam = item;
							map.actionTargetX = x;
							map.actionTargetY = y;
							map.progress = 0;
							return;
						}
					} else if (t == 23 || t == 77 || t == 81) {
						// fences
						cut: {
							switch (item) {
							case Items.PLASTIC_KNIFE:
							case Items.STURDY_CUTTERS:
							case Items.FLIMSY_CUTTERS:
							case Items.LIGHTWEIGHT_CUTTERS:
							case Items.CUTTING_FLOSS:
							case Items.FILE:
								if (checkFatigued()) return;
								reduceDurability(slot);
								break;
							default:
								break cut;
							}
							moveTowards(x * TILE_SIZE, y * TILE_SIZE, 0);
							map.action = ACT_CUTTING;
							map.actionParam = item;
							map.actionTargetX = x;
							map.actionTargetY = y;
							map.progress = 0;
							return;
						}
					} else if (layer == LAYER_VENT && t < 0) {
						// vent slats
						unscrew: {
							switch (item) {
							case Items.SCREWDRIVER:
							case Items.POWERED_SCREWDRIVER:
								if (checkFatigued()) return;
								reduceDurability(slot);
								break;
							default:
								break unscrew;
							}
							moveTowards(x * TILE_SIZE, y * TILE_SIZE, 0);
							map.action = ACT_UNSCREWING;
							map.actionParam = (item == Items.SCREWDRIVER ? 12 : 20) * -t;
							map.actionTargetX = x;
							map.actionTargetY = y;
							map.progress = 0;
							return;
						}
						cut: {
							switch (item) {
							case Items.PLASTIC_KNIFE:
							case Items.STURDY_CUTTERS:
							case Items.FLIMSY_CUTTERS:
							case Items.LIGHTWEIGHT_CUTTERS:
							case Items.CUTTING_FLOSS:
							case Items.FILE:
								if (checkFatigued()) return;
								reduceDurability(slot);
								break;
							default:
								break cut;
							}
							moveTowards(x * TILE_SIZE, y * TILE_SIZE, 0);
							map.action = ACT_CUTTING_VENT;
							map.actionParam = item;
							map.actionTargetX = x;
							map.actionTargetY = y;
							map.progress = 0;
							return;
						}
					}
				} else if (t == -2 && (item == Items.VENT_COVER || item == Items.FAKE_VENT_COVER)) {
					inventory[slot] = Items.ITEM_NULL;
					if (item == Items.FAKE_VENT_COVER) {
						map.setBreakProgress(x, y, LAYER_VENT, 101);
						map.objects[LAYER_VENT][objIdx + 2] = (short) (82 | (1 << 8) | (1 << 10));
					} else {
						map.setBreakProgress(x, y, LAYER_VENT, 95);
						map.objects[LAYER_VENT][objIdx + 2] = (short) (80 | (1 << 8) | (1 << 10));
					}
					return;
				}
				if (layer == LAYER_ROOF && (t == 26 || t == 30)
						&& (item == Items.GRAPPLING_HOOK || item == Items.SHEET_ROPE || item == Items.LENGTH_OF_ROPE)) {
					// roofs

					boolean up = false;
					int direction = this.direction;
					if (t == 26) {
						// horizontal
						check: {
							for (int x2 = x + 1; x2 < map.width; x2++) {
								byte t2 = map.tiles[LAYER_ROOF][y * map.width + x2];
								if (t2 == 26) continue;
								if (t2 == 30) break check;
								if (t2 == 46) {
									up = direction == DIR_UP;
									break check;
								}
								if (t2 == 38) {
									up = direction == DIR_DOWN;
									break check;
								}
							}
							for (int x2 = x - 1; x2 > 0; x2--) {
								byte t2 = map.tiles[LAYER_ROOF][y * map.width + x2];
								if (t2 == 26) continue;
								if (t2 == 30) break check;
								if (t2 == 50) {
									up = direction == DIR_UP;
									break check;
								}
								if (t2 == 52) {
									up = direction == DIR_DOWN;
									break check;
								}
							}
						}
					} else /* (t == 30) */{
						// vertical
						check: {
							for (int y2 = y - 1; y2 > 0; y2--) {
								byte t2 = map.tiles[LAYER_ROOF][y2 * map.width + x];
								if (t2 == 30) continue;
								if (t2 == 26) break check;
								if (t2 == 38) {
									up = direction == DIR_LEFT;
									break check;
								}
								if (t2 == 42) {
									up = direction == DIR_RIGHT;
									break check;
								}
							}
							for (int y2 = y + 1; y2 < map.height; y2++) {
								byte t2 = map.tiles[LAYER_ROOF][y2 * map.width + x];
								if (t2 == 30) continue;
								if (t2 == 26) break check;
 								if (t2 == 46) {
									up = direction == DIR_LEFT;
									break check;
								}
								if (t2 == 50) {
									up = direction == DIR_RIGHT;
									break check;
								}
							}
						}
					}

					switch (direction) {
					case DIR_RIGHT:
						x++;
						if (item == Items.GRAPPLING_HOOK) y--;
						break;
					case DIR_UP:
						y--;
						break;
					case DIR_LEFT:
						if (item == Items.GRAPPLING_HOOK) y--;
						x--;
						break;
					case DIR_DOWN:
						y++;
						break;
					default:
						return;
					}

					t = map.tiles[LAYER_ROOF][y * map.width + x];
					if (Game.getTileCollision(t) != COLL_NONE) {
						Sound.playEffect(Constants.SFX_LOSE);
						return;
					}
					if (t == 48) {
						if (item == Items.GRAPPLING_HOOK) {
							Sound.playEffect(Constants.SFX_LOSE);
							return;
						}
						y++;
						if (Game.getTileCollision(map.tiles[LAYER_GROUND][y * map.width + x]) != COLL_NONE) {
							Sound.playEffect(Constants.SFX_LOSE);
							return;
						}
					} else if (t == 0) {
						if (item == Items.GRAPPLING_HOOK) {
							Sound.playEffect(Constants.SFX_LOSE);
							return;
						}
						if (direction == DIR_UP) y++;
						if (Game.getTileCollision(map.tiles[LAYER_GROUND][y * map.width + x]) != COLL_NONE) {
							Sound.playEffect(Constants.SFX_LOSE);
							return;
						}
					} else if (up != (item == Items.GRAPPLING_HOOK)) {
						Sound.playEffect(Constants.SFX_LOSE);
						return;
					}

					if (direction != DIR_UP && direction != DIR_DOWN) {
						animateToX = x * TILE_SIZE;
					} else {
						animateToX = this.x;
					}
					animateToY = y * TILE_SIZE;
					reduceDurability(slot);
					return;
				}
				if (item == Items.COMB) {
					inventory[slot] = Items.COMB_SHIV | Items.ITEM_DEFAULT_DURABILITY;
					return;
				}
				if (item == Items.TOOTHBRUSH) {
					inventory[slot] = Items.TOOTHBRUSH_SHIV | Items.ITEM_DEFAULT_DURABILITY;
					return;
				}
				if (item == Items.TUBE_OF_TOOTHPASTE
						|| item == Items.SHAVING_CREAM
						|| item == Items.ROLL_OF_DUCT_TAPE) {
					// TODO check for camera
					return;
				}
			}

			if (b == COLL_NONE || layer == LAYER_UNDERGROUND) {
				if (layer == LAYER_UNDERGROUND && map.getBreakProgress(x, y, layer) == 100 && item == Items.TIMBER_BRACE) {
					inventory[slot] = Items.ITEM_NULL;
					map.setBreakProgress(x, y, layer, 101);
					return;
				}
				if (layer == LAYER_GROUND && Game.isDiggable(map.tiles[layer][y * map.width + x])
						&& map.getBreakProgress(x, y, layer) != 0 && (item == Items.DIRT || item == Items.SAND)) {
					// fill hole
					map.setBreakProgress(x, y, layer, 0);
					inventory[slot] = Items.ITEM_NULL;
					return;
				}
				if (((layer == LAYER_UNDERGROUND && (t == 0
						// dig up
						|| (t == 100
						&& Game.isDiggable(map.tiles[LAYER_GROUND][y * map.width + x])
						&& map.getObjectIdxAt(x, y, LAYER_GROUND) == -1)))
						// dig down
						|| (layer == LAYER_GROUND && Game.isDiggable(t)
						&& Game.isDiggable(map.tiles[LAYER_UNDERGROUND][y * map.width + x])
						&& map.getObjectIdxAt(x, y, LAYER_GROUND) == -1))
				) {
					dig: {
						switch (item) {
						case Items.STURDY_SHOVEL:
						case Items.MULTITOOL:
						case Items.STURDY_PICKAXE:
						case Items.LIGHTWEIGHT_SHOVEL:
						case Items.TROWEL:
						case Items.FLIMSY_SHOVEL:
						case Items.LIGHTWEIGHT_PICKAXE:
						case Items.FLIMSY_PICKAXE:
						case Items.PLASTIC_SPOON:
							int p = map.getBreakProgress(x, y, layer);
							if (p > 100 || (layer == LAYER_GROUND && p == 100)
									|| checkFatigued() || checkInventoryFull())
								return;

							// stability check
							if (layer == LAYER_UNDERGROUND && checkStability(x, y)) {
								dialog = "You need to brace the tunnel with supports!";
								dialogTimer = TPS * 2;
								return;
							}

							reduceDurability(slot);
							break;
						default:
							break dig;
						}
						moveTowards(x * TILE_SIZE, y * TILE_SIZE, 0);
						map.action = ACT_DIGGING;
						map.actionParam = item;
						map.actionTargetX = x;
						map.actionTargetY = y;
						map.progress = 0;
						return;
					}
				}
			} else if (b == COLL_DIGGED_WALL) {
				switch (item) {
				case Items.POSTER:
				case Items.FAKE_WALL_BLOCK:
				case Items.FAKE_FENCE:
				case Items.WALL_BLOCK:
					int pos = x + y * map.width;
					// TODO check collision
					if (item == Items.WALL_BLOCK || item == Items.FAKE_FENCE) {
						// put wall back
						if (item == Items.WALL_BLOCK) {
							if (t != -21 && t != -25) return;
						} else /*if (item == Items.FAKE_FENCE)*/ {
							if (t != -77 && t != -81) return;
						}
						map.setBreakProgress(x, y, layer, 90);
						map.tiles[layer][pos] = (byte) -t;
						map.solid[layer][pos] = COLL_SOLID;
						if (USE_TILED_LAYER) {
							map.tiledLayer[layer].setCell(x, y, -t);
						}
					} else {
						// put poster
						if (t != -21 && t != -25) return;
						map.setBreakProgress(x, y, layer, item == Items.POSTER ? 101 : 102);
						map.solid[layer][pos] = COLL_POSTER;
						if (item != Items.POSTER) {
							map.tiles[layer][pos] = (byte) -t;
							if (USE_TILED_LAYER) {
								map.tiledLayer[layer].setCell(x, y, -t);
							}
						}
					}
					inventory[slot] = Items.ITEM_NULL;
					return;
				}
			} else if (b == COLL_DESK) {
				int objIdx = map.getObjectIdxAt(x, y, layer);
				int container = map.getContainer(objIdx);

				if (item == Items.LETTER || item == Items.BOOK) {
					if (itemOwner == map.containers[container + 1]) {
						inventory[slot] = Items.ITEM_NULL;
						if (jobQuota < MAX_JOB_QUOTA && job == (item == Items.LETTER ? JOB_MAILMAN : JOB_LIBRARY)
								&& map.routine == SC_WORK_PERIOD) {
							if ((jobQuota += (MAX_JOB_QUOTA / 5)) >= MAX_JOB_QUOTA) {
								Sound.playEffect(Sound.SFX_HP);
								jobQuota = MAX_JOB_QUOTA;
								map.money += job == JOB_MAILMAN ? 65 : 15;
							} else {
								Sound.playEffect(Sound.SFX_BUY);
							}
						}
					}

					return;
				}
			}

			if (item == Items.UNSIGNED_ID_PAPERS || item == Items.ID_PAPERS) {
				NPC npc = null;
				int n = map.npcNum;
				for (int i = 1; i < n; ++i) {
					if (map.chars[i] != null && map.chars[i].bodyId == Textures.CHECKPOINT_GUARD) {
						npc = map.chars[i];
						break;
					}
				}

				if (npc == null) return;
				int dx = npc.x - x, dy = npc.y - y;
				int dist = dx * dx + dy * dy;
				if (dist < NPC_VIEW_DISTANCE) return;

				npc.dialogTimer = TPS * 3;
				npc.aiWaitTimer = 10;
				npc.dialogNeedLayout = true;
				if (item == Items.ID_PAPERS) {
					map.openCheckpoint();
					npc.dialog = "Seeya tomorrow!";
					return;
				}

				npc.dialog = "Those papers aren't even signed!";
				return;
			}

			if (Game.getItemAttack(item) != 0 && weapon == Items.ITEM_NULL) {
				// equip
				weapon = inventory[slot];
				inventory[slot] = Items.ITEM_NULL;
				return;
			}
			int s;
			if ((s = Game.getItemHeal(item)) != 0) {
				// heal
				inventory[slot] = Items.ITEM_NULL;
				int maxHealth = statStrength >> 1;
				if ((health += s) > maxHealth) health = maxHealth;
				map.addHitMarker(-106, this.x + 5, this.y - 5);
				return;
			}
			if ((s = Game.getItemEnergy(item)) != 0) {
				// restore fatigue
				inventory[slot] = Items.ITEM_NULL;
				if ((map.fatigue -= s) < 0) map.fatigue = 0;
				map.addHitMarker(-107, this.x + 6, this.y - 6);
				return;
			}

			return;
		}
		if (b == COLL_DESK) {
			// carry desk
			int objIdx = map.getObjectIdxAt(x, y, layer);
			map.carryingObject = objIdx;
			map.objects[layer][objIdx + 2] |= 1 << 12;
			map.objects[layer][objIdx + 3] = -1;
			map.objects[layer][objIdx + 4] = -1;
			map.solid[layer][y * map.width + x] = COLL_NONE;
			Sound.playEffect(SFX_PICKUP);
			return;
		}
		if (map.carryingObject != -1) {
			int objIdx = map.carryingObject;
			if (b != COLL_NONE) {
				Sound.playEffect(SFX_LOSE);
				return;
			}
			map.carryingObject = -1;
			map.objects[layer][objIdx + 2] &= ~(1 << 12);
			map.objects[layer][objIdx + 3] = (short) x;
			map.objects[layer][objIdx + 4] = (short) y;
			map.solid[layer][y * map.width + x] = COLL_DESK;
			Sound.playEffect(SFX_THROW);
			return;
		}
		if (map.interactNPC != null) {
			NPC npc = map.interactNPC;

			int dx = npc.x - this.x;
			int dy = npc.y - this.y;
			int d = dx * dx + dy * dy;
			if (npc.health == 0) {
				if (d < TILE_SIZE * TILE_SIZE) {
					Sound.playEffect(Sound.SFX_PICKUP);
					carry = npc;
					npc.carried = true;
				}
			} else if (npc.inmate || npc.guard) {
				chaseTarget = npc;
			}
		}
	}

	private boolean checkStability(int x, int y) {
		for (int ox = -2; ox <= 2; ++ox) {
			for (int oy = -2; oy <= 2; ++oy) {
				if (x + ox < 0 || y + oy < 0
						|| x + ox > map.width || y + oy > map.height
						|| ox == -2 && oy == -2 || ox == -2 && oy == 2
						|| ox == 2 && oy == 2 || ox == 2 && oy == -2)
					continue;
				if ((map.getBreakProgress(x + ox, y + oy, LAYER_GROUND) != 0 && Game.isDiggable(map.tiles[LAYER_GROUND][(y + oy) * map.width + x + ox]))
						|| map.getBreakProgress(x + ox, y + oy, LAYER_UNDERGROUND) == 101) {
					return false;
				}
			}
		}
		return true;
	}
	
	private void playerLsk() {
		if (carry != null || map.carryingObject != -1) {
			return;
		}

		int slot = map.selectedInventory;
		int item = slot != -1 && inventory[slot] != Items.ITEM_NULL ?
				inventory[slot] & Items.ITEM_ID_MASK : -1;
		if (slot != -1) {
			map.lastSelectedInventory = map.selectedInventory;
			map.selectedInventory = -1;
		}

		int x, y;
		byte b;

		switch (direction) {
		case DIR_RIGHT:
			x = 17;
			y = 8;
			break;
		case DIR_UP:
			x = 8;
			y = 3;
			break;
		case DIR_LEFT:
			x = -2;
			y = 8;
			break;
		case DIR_DOWN:
			x = 8;
			y = 17;
			break;
		default:
			return;
		}

		b = getCollision(x, y, true);
		x = (x + this.x) / TILE_SIZE;
		y = (y + this.y) / TILE_SIZE;

		if (item == -1) {
			// pick up item
			int peekItem = map.peekItem(x, y, layer);
			if (peekItem != -1 && peekItem != Items.ITEM_NULL) {
				if (addItem(peekItem, true)) {
					map.deleteItem(x, y, layer);
				} else {
					dialog = "Inventory full";
					dialogTimer = TPS * 2;
				}
				return;
			}
			if (b == COLL_NONE) {
				if (layer == LAYER_GROUND && map.getBreakProgress(x, y, layer) == 100) {
					// enter tunnel
					layer = LAYER_UNDERGROUND;
					xFloat = this.x = x * TILE_SIZE;
					yFloat = this.y = y * TILE_SIZE;
					map.resetCamera = true;
					return;
				}
				if (layer == LAYER_UNDERGROUND && map.getBreakProgress(x, y, LAYER_GROUND) == 100) {
					// exit tunnel
					layer = LAYER_GROUND;
					xFloat = this.x = x * TILE_SIZE;
					yFloat = this.y = y * TILE_SIZE;
					map.resetCamera = true;
					return;
				}
			}
		}

		if (b != COLL_NONE) {
			int idx = map.getObjectIdxAt(x, y, layer);
			int obj = idx == -1 ? -1 : map.objects[layer][idx + 1];

			if (b == COLL_DESK) {
				if (obj == Objects.PLAYER_DESK) {
					map.openContainer(idx);
					return;
				}
				Sound.playEffect(Sound.SFX_OPEN);
				map.action = ACT_SEARCHING;
				map.actionTargetX = x;
				map.actionTargetY = y;
				map.progress = 0;
				return;
			}
			if (b == COLL_TABLE) {
				if (obj == Objects.SERVING_TABLE
						&& animation != ANIM_FOOD
						// if there is food left
						&& (map.objects[layer][idx + 2] & 0xFF) != 2) {
					// pick food
					animation = ANIM_FOOD;
					Sound.playEffect(Sound.SFX_PICKUP);
					return;
				}
				if (obj == Objects.CUTLERY_TABLE) {
					map.openContainer(idx);
					return;
				}
				if (obj == Objects.TRAINING_INTERNET) {
					// learn
					if (checkFatigued()) return;
					Sound.playEffect(Sound.SFX_OPEN);
					map.action = ACT_READING;
					map.progress = 0;
					map.fatigue += 5;
					return;
				}
			}
			if (b == COLL_SOLID_INTERACT) {
				switch (obj) {
				case Objects.TRAINING_BOOKSHELF:
					// learn
					if (checkFatigued()) return;
					Sound.playEffect(Sound.SFX_OPEN);
					map.action = ACT_READING;
					map.progress = 0;
					map.fatigue += 5;
					return;
				case Objects.CABINET:
					// hide
					animateToX = x * TILE_SIZE;
					animateToY = y * TILE_SIZE;
					animatingInCabinet = true;
					Sound.playEffect(Sound.SFX_DOOR);
					return;
				case Objects.PLAYER_BED:
					if (map.bedDummyPlaced) {
						if (!addItem(Items.BED_DUMMY | Items.ITEM_DEFAULT_DURABILITY, true))
							return;
						map.bedDummyPlaced = false;
						return;
					}
					if ((map.objects[layer][idx + 2] & 0xFF) == 160) {
						if (!addItem(Items.BED_SHEET, true))
							return;
						map.objects[layer][idx + 2]++;
					} else if ((map.objects[layer][idx + 2] & 0xFF) == 161) {
						if (!addItem(Items.PILLOW, true))
							return;
						map.objects[layer][idx + 2]++;
					}
					return;
				case Objects.BED:
					if ((map.objects[layer][idx + 2] & 0xFF) == 163) {
						if (!addItem(Items.BED_SHEET, true))
							return;
						map.objects[layer][idx + 2]++;
					} else if ((map.objects[layer][idx + 2] & 0xFF) == 164) {
						if (!addItem(Items.PILLOW, true))
							return;
						map.objects[layer][idx + 2]++;
					}
					return;
				case Objects.CHAIR:
					// sit
					animateToX = x * TILE_SIZE;
					animateToY = y * TILE_SIZE;
					direction = pathEndDir = map.solid[0][x + (y + 1) * map.width] == COLL_TABLE ? DIR_DOWN : DIR_UP;
					int seat = map.getSeatIndex(map.canteenSeatsPositions, x, y);
					if (seat != -1) {
						int tx = x * TILE_SIZE;
						int ty = y * TILE_SIZE;
						if (map.canteenSeatsPositions[seat + 1] != -1) {
							// push npc from their seat
							Sound.playEffect(Sound.SFX_ENHIT);
							int n = map.npcNum;
							for (int i = 1; i < n; ++i) {
								NPC npc = map.chars[i];
								if (npc != null && npc.sitting
										&& npc.x == tx && npc.y == ty) {
									// TODO
									npc.aiState = AI_RESET;
									npc.aiWaitTimer = TPS;
									npc.statOpinion -= 5;
									break;
								}
							}
						}
						map.canteenSeatsPositions[seat + 1] = (short) id;
					}
					sitting = true;
					return;

				case Objects.TOILET:
					map.openContainer(idx);
					return;

				case Objects.JOB_DELIVERIES_TRUCK:
					if (job == JOB_DELIVERIES) {
						addItem(rng.nextInt(2) == 0 ?
								(Items.PACKAGE_A | Items.ITEM_DEFAULT_DURABILITY) :
								(Items.PACKAGE_B | Items.ITEM_DEFAULT_DURABILITY), true);
					}
					return;
				case Objects.JOB_MAILROOM_FILE:
					if (job == JOB_MAILMAN && map.routine == SC_WORK_PERIOD) {
						addItem(Items.LETTER | Items.ITEM_DEFAULT_DURABILITY
								| (map.pickRandomNPC(false, true).id << Items.ITEM_OWNER_SHIFT), true);
					}
					return;
				case Objects.JOB_BOOK_CHEST:
					if (job == JOB_LIBRARY) {
						if (map.routine == SC_WORK_PERIOD) {
							addItem(Items.BOOK | Items.ITEM_DEFAULT_DURABILITY, true);
						} else {
							addItem(Items.BOOK | Items.ITEM_DEFAULT_DURABILITY
									| (map.pickRandomNPC(false, true).id << Items.ITEM_OWNER_SHIFT), true);
						}
					}
					return;

				case Objects.STASH:
					// open stash
					//noinspection StatementWithEmptyBody
					while (!Game.isIllegal(item = rng.nextInt(192)));
					item |= Items.ITEM_DEFAULT_DURABILITY;
					if (addItem(item, true)) {
						// TODO animate
						map.objects[layer][idx + 1] = -Objects.STASH;
						map.objects[layer][idx + 2] |= 1 << 12;
						map.solid[layer][y * map.width + x] = COLL_NONE;
					} else {
						dialog = "Inventory full";
						dialogTimer = TPS * 2;
					}
					return;
				}
			}
			if (b == COLL_WALL_INTERACT) {
				switch (obj) {
				case Objects.JOB_SELECTION:
					Sound.playEffect(Sound.SFX_OPEN);
					map.jobBoardOpen = 0;
					map.selectedSlot = 0;
					return;
				}
			}
			if (b == COLL_CHEST) {
				switch (obj) {
				case Objects.JOB_CLEANING_SUPPLIES:
				case Objects.JOB_GARDENING_TOOLS:
					map.openContainer(idx);
					return;

				case Objects.JOB_DIRTY_LAUNDRY:
					// take laundry
					addItem((rng.nextInt(2) == 0 ? Items.DIRTY_GUARD_OUTFIT : Items.DIRTY_INMATE_OUTFIT)
							| Items.ITEM_DEFAULT_DURABILITY, true);
					return;
				case Objects.JOB_RAW_METAL:
					// take metal
					addItem(Items.SHEET_OF_METAL | Items.ITEM_DEFAULT_DURABILITY, true);
					return;
				case Objects.JOB_RAW_WOOD:
					// take wood
					addItem(Items.TIMBER | Items.ITEM_DEFAULT_DURABILITY, true);
					return;
				case Objects.FREEZER:
					addItem((map.map == MAP_SANPANCHO ? Items.UNCOOKED_BURRITO : Items.UNCOOKED_FOOD) | Items.ITEM_DEFAULT_DURABILITY, true);
					return;
				case Objects.JOB_FABRIC_CHEST:
					addItem(Items.FABRIC | Items.ITEM_DEFAULT_DURABILITY, true);
					return;
				}
			}
			if (b == COLL_GYM) {
				if (checkFatigued()) return;
				// sit
				animateToX = x * TILE_SIZE;
				animateToY = y * TILE_SIZE;
				gymObjectIdx = idx;
				gymObject = obj;
				if (obj == Objects.TRAINING_TREADMILL) {
					animateToX -= 4;
					animateToY -= 4;
					direction = pathEndDir = DIR_RIGHT;
				} else {
					direction = pathEndDir = DIR_DOWN;
					if (obj == Objects.TRAINING_WEIGHT) {
						map.objects[LAYER_GROUND][idx + 2] = (short) (13 | (map.objects[LAYER_GROUND][idx + 2] & 0xFF00));
					}
				}
				int seat = map.getSeatIndex(map.gymPositions, x, y);
				if (seat != -1) {
					if (map.gymPositions[seat + 1] != -1) {
						// push npc from their seat
						Sound.playEffect(Sound.SFX_ENHIT);
						int n = map.npcNum;
						for (int i = 1; i < n; ++i) {
							NPC npc = map.chars[i];
							if (npc != null && npc.training
									&& npc.x == animateToX && npc.y == animateToY) {
								// TODO
								npc.aiState = AI_RESET;
								npc.aiWaitTimer = TPS;
								npc.statOpinion -= 5;
								break;
							}
						}
					}
					map.gymPositions[seat + 1] = (short) id;
				}
				map.trainingRepeats = 0;
				map.trainingTimer = 0;
				map.trainingLastKey = 0;
				map.trainingBlocked = false;
				training = true;
				return;
			}
			if (b == COLL_NOT_SOLID_INTERACT) {
				if (obj == Objects.LADDER_UP) {
					xFloat = this.x = map.objects[layer][idx + 3] * TILE_SIZE;
					yFloat = this.y = (map.objects[layer][idx + 4] - 1) * TILE_SIZE;
					layer++;
					if (map.getObjectIdxAt(x, y, layer) == -1) {
						layer++;
					}
					chaseTarget = null;
					map.resetCamera = true;
					return;
				}
				if (obj == Objects.LADDER_DOWN) {
					xFloat = this.x = map.objects[layer][idx + 3] * TILE_SIZE;
					yFloat = this.y = (map.objects[layer][idx + 4] + 1) * TILE_SIZE;
					layer--;
					if (map.getObjectIdxAt(x, y, layer) == -1) {
						layer--;
					}
					chaseTarget = null;
					map.resetCamera = true;
					return;
				}
				if (obj == Objects.VENT) {
					int p = map.getBreakProgress(x, y, layer);
					if (p == 100) {
						xFloat = this.x = map.objects[layer][idx + 3] * TILE_SIZE;
						yFloat = this.y = map.objects[layer][idx + 4] * TILE_SIZE;
						layer--;
						chaseTarget = null;
						map.resetCamera = true;
					} else if (p == 101 && !checkInventoryFull()) {
						map.setBreakProgress(x, y, LAYER_VENT, 100);
						map.objects[LAYER_VENT][idx + 2] = (short) (81 | (1 << 8) | (1 << 10));
						addItem(Items.FAKE_VENT_COVER, true);
					}
					return;
				}
			}
			if (b == COLL_POSTER && item == -1) {
				// take poster
				int p = map.getBreakProgress(x, y, layer);
				int pos = y * map.width + x;
				if (p == 101) {
					if (!addItem(Items.POSTER | Items.ITEM_DEFAULT_DURABILITY, true)) {
						dialog = "Inventory full";
						dialogTimer = TPS * 2;
						return;
					}
				} else {
					byte t = map.tiles[layer][pos];
					if (t == 21 || t == 25) {
						if (!addItem(Items.FAKE_WALL_BLOCK | Items.ITEM_DEFAULT_DURABILITY, true)) {
							dialog = "Inventory full";
							dialogTimer = TPS * 2;
							return;
						}
//					} else if (!addItem(Items.FAKE_FENCE | Items.ITEM_DEFAULT_DURABILITY, true)) {
//						dialog = "Inventory full";
//						dialogTimer = TPS * 2;
//						return;
					}
					map.tiles[layer][pos] = (byte) -t;
				}
				map.effects[0] = 208;
				map.effects[1] = 2;
				map.effects[2] = x * TILE_SIZE;
				map.effects[3] = y * TILE_SIZE;
				map.solid[layer][pos] = COLL_DIGGED_WALL;
				map.setBreakProgress(x, y, layer, 100);
				return;
			}
		}

		x = (this.x + 7) / TILE_SIZE;
		y = (this.y + 7) / TILE_SIZE;
		b = map.solid[layer][y * map.width + x];

		// drop selected item
		if (item != -1) {
			if (map.peekItem(x, y, layer) != Items.ITEM_NULL || map.solid[layer][x + y * map.width] != COLL_NONE) {
				Sound.playEffect(Sound.SFX_LOSE);
			} else {
				map.addItem(x, y, inventory[slot], layer);
				Sound.playEffect(Sound.SFX_THROW);
				inventory[slot] = Items.ITEM_NULL;
			}
			return;
		}

		if (climbed) {
			// vents
			int idx = getNearbyDirtOrVent(false);
			if (idx == -1) return;

			x = map.objects[LAYER_VENT][idx + 3];
			y = map.objects[LAYER_VENT][idx + 4];

			int p = map.getBreakProgress(x, y, LAYER_VENT);
			if (p == 100) {
				xFloat = this.x = x * TILE_SIZE;
				yFloat = this.y = y * TILE_SIZE;
				layer++;
				chaseTarget = null;
				map.resetCamera = true;
				return;
			}
			if (p == 101 && !checkInventoryFull()) {
				map.setBreakProgress(x, y, LAYER_VENT, 100);
				map.objects[LAYER_VENT][idx + 2] = (short) (81 | (1 << 8) | (1 << 10));
				addItem(Items.FAKE_VENT_COVER, true);
			}
			return;
		}

		if (b == COLL_NOT_SOLID_INTERACT) {
			int idx = map.getObjectIdxAt(x, y, layer);
			int obj = idx == -1 ? -1 : map.objects[layer][idx + 1];
			if (obj == Objects.LADDER_UP) {
				xFloat = this.x = map.objects[layer][idx + 3] * TILE_SIZE;
				yFloat = this.y = (map.objects[layer][idx + 4] - 1) * TILE_SIZE;
				layer++;
				if (map.getObjectIdxAt(x, y, layer) == -1) {
					layer++;
				}
				chaseTarget = null;
				map.resetCamera = true;
				return;
			}
			if (obj == Objects.LADDER_DOWN) {
				xFloat = this.x = map.objects[layer][idx + 3] * TILE_SIZE;
				yFloat = this.y = (map.objects[layer][idx + 4] + 1) * TILE_SIZE;
				layer--;
				if (map.getObjectIdxAt(x, y, layer) == -1) {
					layer--;
				}
				chaseTarget = null;
				map.resetCamera = true;
				return;
			}
			if (obj == Objects.VENT) {
				int p = map.getBreakProgress(x, y, layer);
				if (p == 100) {
					xFloat = this.x = map.objects[layer][idx + 3] * TILE_SIZE;
					yFloat = this.y = (map.objects[layer][idx + 4] + 1) * TILE_SIZE;
					layer--;
					chaseTarget = null;
					map.resetCamera = true;
				} else if (p == 101 && !checkInventoryFull()) {
					map.setBreakProgress(x, y, LAYER_VENT, 100);
					map.objects[LAYER_VENT][idx + 2] = (short) (81 | (1 << 8) | (1 << 10));
					addItem(Items.FAKE_VENT_COVER, true);
				}
				return;
			}
		}

		{
			int peekItem = map.peekItem(x, y, layer);
			if (peekItem != -1 && peekItem != Items.ITEM_NULL) {
				// pick up item
				if (addItem(peekItem, true)) {
					map.deleteItem(x, y, layer);
				} else {
					dialog = "Inventory full";
					dialogTimer = TPS * 2;
				}
				return;
			}
			if (b == COLL_NONE) {
				if (layer == LAYER_GROUND && map.getBreakProgress(x, y, layer) == 100) {
					// enter tunnel
					layer = LAYER_UNDERGROUND;
					xFloat = this.x = x * TILE_SIZE;
					yFloat = this.y = y * TILE_SIZE;
					map.resetCamera = true;
					return;
				}
				if (layer == LAYER_UNDERGROUND && map.getBreakProgress(x, y, LAYER_GROUND) == 100
						&& map.getObjectIdxAt(x, y, LAYER_GROUND) == -1) {
					// exit tunnel
					layer = LAYER_GROUND;
					xFloat = this.x = x * TILE_SIZE;
					yFloat = this.y = y * TILE_SIZE;
					map.resetCamera = true;
					return;
				}
			}
		}

		if (map.interactNPC != null) {
			NPC npc = map.interactNPC;

			if (npc.health <= 0) {
				// loot
				map.inventoryOpen = npc;
				map.lastSelectedInventory = map.selectedInventory;
				Sound.playEffect(Sound.SFX_OPEN);
//			} else if (npc.asking) {
//				// TODO favor dialog
			} else {
				// open profile
				map.profileOpen = npc;
				map.profileTab = npc.selling ? 2 : 0;
				map.lastSelectedInventory = map.selectedInventory;
				map.selectedInventory = 0;
				map.selectedSlot = -1;
//								map.outOfRange = map.player.canSee(this);
				Sound.playEffect(Sound.SFX_OPEN);

				if (npc.dialogTimer == 0) {
					if (!talked) {
						npc.statOpinion++;
						talked = true;
					} else talked = false;

					if (npc.guard) {
						npc.dialog = Game.getSpeechText(Game.TEXT_GUARD_TALK, rng.nextInt(Game.TEXT_GUARD_TALK_COUNT));
					} else {
						// TODO
						if (npc.statOpinion < 50) {
							npc.dialog = Game.getSpeechText(Game.TEXT_REP_1, rng.nextInt(Game.TEXT_REP_1_COUNT));
						} else if (npc.statOpinion < 80) {
							npc.dialog = Game.getSpeechText(Game.TEXT_REP_2, rng.nextInt(Game.TEXT_REP_2_COUNT));
						} else {
							npc.dialog = Game.getSpeechText(Game.TEXT_REP_3, rng.nextInt(Game.TEXT_REP_3_COUNT));
						}
					}
					npc.dialogNeedLayout = true;
					npc.dialogTimer = TPS * 2;

					map.addHitMarker(-108, npc.x + 6, npc.y - 6);
				}
			}
		}
	}

	void respawnPlayer() {
		layer = LAYER_GROUND;
		animation = ANIM_LYING;
		health = statStrength / 3;
		// fatigure gets subtracted instead of resetting to 0
		map.fatigue -= 50;
		if (map.fatigue < 0) map.fatigue = 0;
		map.heat = 0;
		fighting = 0;
		stealing = 0;
		map.routineHeatCooldown = TPS * 10;
		if (map.money > 0) {
			int r = map.money / 10 - rng.nextInt(2);
			if (r <= 0) r = 1;
			map.money -= r;
		}

		if (map.routine == SC_LIGHTSOUT || map.lockdown) {
			// send to cell bed
			xFloat = x = bedX * TILE_SIZE;
			yFloat = y = bedY * TILE_SIZE + 2;
		} else {
			// send to medical bed
			int obj = map.findObject(Objects.MEDICAL_BED, LAYER_GROUND, 0);
			xFloat = x = map.objects[LAYER_GROUND][obj + 3] * TILE_SIZE;
			yFloat = y = (map.objects[LAYER_GROUND][obj + 4] - 1) * TILE_SIZE + 2;
		}

		// reset outfit and weapon, remove contraband items from inventory
		outfitItem = Items.INMATE_OUTFIT | Items.ITEM_DEFAULT_DURABILITY;
		outfitId = Textures.OUTFIT_INMATE;
		weapon = Items.ITEM_NULL;
		for (int i = 0; i < 6; ++i) {
			if (Game.isIllegal(inventory[i] & Items.ITEM_ID_MASK)) {
				inventory[i] = Items.ITEM_NULL;
			}
		}

		// release input keys
		map.keyStates &= ~(GameCanvas.UP_PRESSED | GameCanvas.DOWN_PRESSED | GameCanvas.LEFT_PRESSED | GameCanvas.RIGHT_PRESSED);
	}

	NPC getInteractNPC() {
		NPC[] chars = map.chars;
		int n = map.npcNum;
		NPC bestFacing = null;
		int bestFacingDist = Integer.MAX_VALUE;

		NPC bestOther = null;
		int bestOtherDist = Integer.MAX_VALUE;

		for (int i = 1; i < n; ++i) {
			NPC other = chars[i];
			if (other == null || other == this || other.layer != layer) continue;

			int dx = other.x - x;
			int dy = other.y - y;
			int dist = dx * dx + dy * dy;

			if (dist > NPC_INTERACT_DISTANCE || !canSee((other.x + 7) / TILE_SIZE, (other.y + 7) / TILE_SIZE)) continue;

			facing: {
				switch (this.direction) {
				case DIR_RIGHT:
					if (dx > 0 || Math.abs(dx) < Math.abs(dy)) break facing;
					break;
				case DIR_LEFT:
					if (dx > 0 || Math.abs(dx) < Math.abs(dy)) break facing;
					break;
				case DIR_UP:
					if (dy < 0 || Math.abs(dy) < Math.abs(dx)) break facing;
					break;
				case DIR_DOWN:
					if (dy < 0 || Math.abs(dy) < Math.abs(dx)) break facing;
					break;
				}
				if (dist < bestFacingDist) {
					bestFacing = other;
					bestFacingDist = dist;
				}
				continue;
			}

			if (dist < bestOtherDist) {
				bestOther = other;
				bestOtherDist = dist;
			}
		}

		return bestFacing != null ? bestFacing : bestOther;
	}

	int getNearbyDirtOrVent(boolean dirt) {
		if (dirt && layer != LAYER_GROUND) return -1;
		short[] objects = map.objects[dirt ? LAYER_GROUND : LAYER_VENT];
		if (objects == null) return -1;

		int x = (this.x + 7) / TILE_SIZE;
		int y = (this.y + 7) / TILE_SIZE;
		int x1 = x - 1, y1 = y - 1;
		int x2 = x + 1, y2 = y + 1;

		int n = objects[0] << 2;
		for (int idx = 0; idx < n; idx += 4) {
			int ox = objects[idx + 3], oy = objects[idx + 4];
			if ((x == ox && y == oy)
					|| (ox >= x1 && ox <= x2 && oy >= y1 && oy <= y2)) {
				int obj = objects[idx + 1];
				if (dirt ? (obj != Objects.OUTSIDE_DIRT && obj != Objects.FLOOR_DIRT) : obj != Objects.VENT)
					continue;
				return idx;
			}
		}
		return -1;
	}

	boolean checkFatigued() {
		if (map.fatigue >= 100) {
			Sound.playEffect(Sound.SFX_LOSE);
			dialog = "You are too fatigued";
			dialogTimer = TPS * 2;
			return true;
		}
		return false;
	}

	boolean checkInventoryFull() {
		for (int i = 0; i < 6; ++i) {
			if (inventory[i] == Items.ITEM_NULL) {
				return false;
			}
		}
		dialog = "Inventory full";
		dialogTimer = TPS * 2;
		return true;
	}

	void reduceDurability(int slot) {
		int item = inventory[slot] & Items.ITEM_ID_MASK;
		int v = (inventory[slot] & Items.ITEM_DURABILITY_MASK) >> Items.ITEM_DURABILITY_SHIFT;

		switch (item) {
		case Items.TUBE_OF_TOOTHPASTE:
		case Items.SHEET_ROPE:
			v -= 50;
			break;
		case Items.CONTRABAND_POUCH:
		case Items.LENGTH_OF_ROPE:
			v -= 25;
			break;
		case Items.SHAVING_CREAM:
		case Items.GRAPPLING_HOOK:
			v -= 20;
			break;
		case Items.PLASTIC_FORK:
		case Items.PLASTIC_KNIFE:
		case Items.PLASTIC_SPOON:
		case Items.DURABLE_CONTRABAND_POUCH:
			v -= 15;
			break;
		case Items.FILE:
		case Items.SCREWDRIVER:
		case Items.PLASTIC_WORK_KEY:
		case Items.PLASTIC_UTILITY_KEY:
		case Items.PLASTIC_STAFF_KEY:
		case Items.PLASTIC_CELL_KEY:
		case Items.PLASTIC_ENTRANCE_KEY:
		case Items.CROWBAR: // TODO ?
			v -= 10;
			break;
		case Items.FLIMSY_CUTTERS:
		case Items.FLIMSY_PICKAXE:
		case Items.FLIMSY_SHOVEL:
		case Items.CUTTING_FLOSS:
			v -= 8;
			break;
		case Items.LIGHTWEIGHT_CUTTERS:
		case Items.LIGHTWEIGHT_PICKAXE:
		case Items.LIGHTWEIGHT_SHOVEL:
		case Items.TROWEL:
		case Items.POWERED_SCREWDRIVER:
			v -= 5;
			break;
		case Items.STURDY_CUTTERS:
		case Items.STURDY_PICKAXE:
		case Items.STURDY_SHOVEL:
		case Items.MULTITOOL: // TODO ?
			v -= 3;
			break;
		}

		if (v <= 0) {
			StringBuffer sb = Game.stringBuffer;
			sb.setLength(0);
			dialog = sb.append("The ").append(Game.getItemName(item)).append(" breaks...").toString();
			dialogTimer = TPS * 2;
			inventory[slot] = Items.ITEM_NULL;
			return;
		}
		inventory[slot] = (inventory[slot] & ~Items.ITEM_DURABILITY_MASK) | (v << Items.ITEM_DURABILITY_SHIFT);
	}

//endregion Player

}
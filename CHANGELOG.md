# Changelog

## 0.18.0

- **New tutorials you learn by doing.** Boot Camp and Dogfighting used to be drones to shoot while tips scrolled by. Now they
  are twelve short lessons that wait until you have done what they ask.
  - Fly through rings to learn steering. A picture of a phone or a thumb shows which way to go for the next one.
  - Controls appear one at a time, and a ring closes in on the one the lesson is about.
  - Time slows down when a missile gets close, so there is a moment to find ROLL. Each one you dodge comes faster.
  - Overheat your guns on purpose, and reset them while the needle moves at half speed.
  - You can't fail or be shot down before the last fight, and any lesson can be skipped.
- The first lesson lets you switch between tilting and the touch stick, to find out which one you like.
- New players are offered Boot Camp when they first open the game. How to Fly has buttons for both tutorials.

## 0.17.3

- **Green means on target.** The box ahead of your target used to turn green as soon as your shots bent toward it, and many
  of those were never going to hit, above all from far away. Now it is green when a shot fired at that moment is on course.
  It can still miss if the target turns away. Your shots bend just as much as before.
- **The railgun says the same.** While it charges, the box sits right on your target and is green when your aim is good. The
  ring is thin and shows the charge: blue while it fills, bright green for full damage, and dim once that moment has
  passed. Both green means fire.
- **The railgun marks whoever you point at** while it charges. Before, it could hold on to an enemy off to the side.
- The four lines that closed in on the crosshair while the railgun charged are gone. The ring shows the same thing.
- **A touch of aim help for the railgun:** a slug turns by up to half a degree if that is enough to hit your target.
  Computer pilots don't get it.
- **Less battery:** menus draw at most about 60 times a second and a paused match 30, unless you touch it. The motion
  sensors only run while you fly with tilt. The screen can switch itself off in menus, but not in flight or in a lobby.
  With the sound at zero, no sound is worked out. Flying is as smooth as before.
- **Balance:** every ship, gun, missile, module and survival upgrade was compared in thousands of simulated fights, and
  what stood out was brought closer to the rest. The Talon, the pulse cannon, homing missiles and how fast anything locks
  are as before. So is the railgun, apart from its aim.
  - **Ships:** the Dart is tougher (hull 70 to 78, shield 60 to 68). The Bulwark is a little faster and turns 5% faster.
    The Broadside, with its four guns, is less tough (hull 110 to 95, shield 85 to 72).
  - **Guns:** beam laser 26 to 20 damage, lance laser 85 to 68, scatter gun 6 to 7 for each bolt.
  - **Anti-matter missile:** its own blast no longer hurts the ship it hit a second time, and it takes 25 s to reload
    instead of 20. Torpedoes don't hit a ship twice either. Against stations and turrets nothing changes.
  - **Cloaking device:** shooting ends it. It lasts 4 s instead of 6, and is ready again after 30 s instead of 20.
  - **Defense matrix:** takes 40% off every missile hit. Before, it took 25% off blasts only, so homing missiles got
    through in full. Rolls come back faster too.
  - **Armor plate** gives 50% more hull instead of 40%. The **afterburner** has a little more boost and refills faster.
  - **Shield generator** gives 40% more shield instead of 45%, and its recharge is a little slower. A **shield battery**
    gives back 65% of the shield each time instead of all of it.
  - **Survival upgrades:** Rapid Fire 18% to 20%, Bigger Shield 25% to 20%.
- In a multiplayer match, all phones should have the same version.

## 0.17.2

- **Tilt steering works on tablets.** Many tablets count landscape as upright, and the game took that for a hard turn to
  the side. Phones steer as before.
- Sound no longer risks playing twice at once when you leave the game and come straight back while headphones disconnect.
- An exported save is no longer empty if Android closes the game while you pick where to put it.
- An imported save is stored right away.

## 0.17.1

- **Pick parts from a list:** tap a gun, pylon, bay or paint to see everything that fits there, with what it does. The bars
  show what you gain in green and what you lose in red, and holding a finger on a part shows that without fitting it.
- **Reset to default:** a button in the hangar puts back the gun, pylon and bays a ship came with. Your paint and saved
  loadouts stay.
- **Interceptor and fighter are only a button in flight now.** They are two ways to fly any ship, but the hangar made them
  look like two kinds of ship. Your next flight starts the way you last flew.
- **A screen for your loadouts:** SAVE AS LOADOUT is under the list, and each one can be renamed, duplicated or deleted.
  The hangar shows the name of the one you are flying.
- **Save changes to a loadout:** when you change something, every loadout gets a SAVE button. The one you started from saves
  at once, and overwriting any other asks first.
- **Undo:** tapping another loadout replaces changes you haven't saved, and UNDO brings them back.
- **Names stay unique:** if a name is taken, you can overwrite the old loadout or pick another name.
- **Smoother:** the game makes up to two thirds less throwaway memory each frame in a fight, and sends the graphics chip
  about half as many commands in arenas with rocks and girders. How it plays hasn't changed.
- Kicking a player and importing a save file now ask in the same box as everything else.
- A railgun trail from the last match no longer shows up at the start of the next.
- For anyone who works on the code: it is sorted into smaller files with sections and comments, the wiki has a page on
  where to change what, unused code is gone, and there are new checks for that.

## 0.17.0

- **Change between interceptor and fighter in flight.** Tap the button at the top left: interceptor to follow, escort and
  strike, fighter for tight dogfights. You get a short sound and a message. The hangar still sets how a mission starts.
- **Railgun**, for the missile slot. Hold to charge, let go to fire. The slug hits at once, goes through ships and does 120
  damage, or 180 if you let go while the ring is green. No lock, no aim assist, two slugs per pylon.
- **Lance laser**, a new main gun: one heavy shot at a time, nearly instant, from very far away.
- **The fusion torpedo is now the siege torpedo:** slower, with double damage and a wider blast against turrets, stations
  and dreadnoughts.
- **A line about every pilot** in the table after a match: longest hit, best aim, who they kept shooting down and more.
- **Saved loadouts:** keep up to five for each ship under a name, in the hangar.
- **Save file:** export your settings, loadouts and progress to a file and import them again, in Settings.
- **The touch stick is invisible until you touch the screen.** It appears under your thumb and goes away when you lift it.
- **Stick size** is a new setting, from 50% to 200%. The edge of the ring is a full turn at any size. Sensitivity no longer
  changes how big the ring is: above 100% you reach a full turn before the edge, and below 100% the middle is gentler.
- **Fairer multiplayer:** guests saw other ships a little behind where they really were, so many good shots missed. Now
  the host judges a guest's shots by what was on that guest's screen, and ships move without trailing behind.
- The warning sound for getting close to the edge of the zone is back. It had gone missing in 0.16.0.
- The second tutorial lends you homing missiles if your ship carries something that doesn't lock on.
- Everyone in a multiplayer game needs this version.

## 0.16.0

- **The touch stick stays put.** It still appears wherever your thumb lands, but it no longer slides along when you push past
  its edge, so center and full turn stay in the same place until you let go. If a palm rests on the screen too, the finger
  that moves most steers.
- **Faster start.** The sound effects come ready-made with the app. Before, the phone made them all again every time you
  opened the game, and the first ones could be missing. The app is about 5 MB for it.
- **The code was reorganized** to make it easier to keep going for years: a current Java and current build tools, one
  layout for all of it, files split by topic, and more checks before a release. Flying, fighting and looks are the same.
- 0.16.0 and 0.15.0 can play together.

## 0.15.0

- **A proper leaderboard after every match:** kills, ships lost, damage, how many shots hit and best streak for every pilot,
  plus flags captured or time on the hill in those modes. Nothing that happens after the end counts anymore.
- **A new lobby for multiplayer.** Everyone sees who flies on which side. The host can add bots to either side, move bots
  and players across, set each bot's skill on its own, and kick a bot or a player.
- **Rematch votes in multiplayer.** Everyone can vote on the score sheet. The rematch starts at once if everybody wants
  it, or after ten seconds if more than half do. Before, only the host could start again, from the lobby.
- **After a mission** you see what each medal takes and what the next mission is. PLAY AGAIN starts the same
  mission over at once, also after a win.
- **Bot Battle has the same setup as the lobby.** Pick the sides, add or remove bots, and set how good each one is. Up to
  eight a side.
- **All the menus match now.** Same margins, rows and buttons everywhere, and on long phones everything stays clear of the
  camera hole. Briefings list what each medal takes in the same words as the score sheet.
- **Smoother flying.** The game makes about half as much garbage for Android to clean up in a fight, which is what causes
  small hitches, and it no longer overwrites drawing data the graphics chip may still be reading.
- **A simpler pause menu:** Resume, Restart, Settings and Exit. The controls and field of view it used to repeat are in
  Settings, one tap away.
- 0.15.0 and 0.14.2 can play together, but a phone on 0.14.2 can't vote and doesn't have the new lobby.

## 0.14.2

- **A simpler aiming box.** It is green while the soft lock is on and amber when it isn't. The filled version is gone.
- **Shots fly 40% faster,** back to the speed they had before 0.13.0, and reach as far as before. That goes for everyone.
- **The soft lock is weaker** to make up for it. You have to aim a bit closer to the box, and shots bend at most half of the
  way.
- **Computer pilots aim like people.** They used to know your exact course at every moment. Now they notice a turn a moment
  late and their hands aren't perfectly steady, so hard turns throw off their aim. Better pilots are quicker and steadier.
- **The edge of the combat zone is solid.** Fly into it and you bounce off and take some damage. At a shallow angle you slide
  along it. Shots and missiles stop there too.
- **Ramming.** Ships no longer fly through each other. Hit an enemy head-on and you both take the same damage, more the
  faster you close: about half a ship at cruising speed, both ships if you're both boosting. You get the kill if they don't make it.
  Teammates just bump. Computer pilots try to swerve out of the way.
- Multiplayer needs 0.14.2 on every phone.

## 0.14.1

- **All settings from the pause menu.** Pause a battle and tap SETTINGS to change the sensitivity or anything else, then go
  straight back in. Difficulty and callsign count from your next mission.
- **Taps on the pause menu** no longer reach the flight buttons behind it.
- **Medals** go by the difficulty you started the mission on.
- 0.14.1 and 0.14.0 can play together.

## 0.14.0

- **Guns are more forgiving.** Aim within a few degrees of the box ahead of your target and your shots bend part of the
  way toward it. The box turns green when it helps. It never turns your ship, and wild shots still miss. Computer
  pilots don't get it.
- **Guns overheat.** Hold the trigger too long and they cook off for a few seconds. Pulse cannons last 3.4 seconds, beam
  lasers 3 and scatter guns 2.4, and each cools at its own pace. Computer pilots have to live with it too.
- **Quick reset.** While your guns are out, a needle crosses a gauge under the crosshair and around the gun button. Lift
  and tap GUN in the green and they are back at once. You get one try. Comes with its own sounds.
- **Steering no longer dies in a steep climb or dive.** Interceptors used to stop dead at 80 degrees, and turning up there
  mostly spun the view. Now they turn at full speed in every direction. Pull right over the top and you loop. Let go
  while upside down and the ship rolls itself level.
- **Touch steering no longer gets lost** when one thumb lands just as the other lifts, or when a palm or a resting finger
  touches the screen before your thumb does. A palm at the very edge no longer pulls the ship to one side. Starting a drag near the middle or near the top of the screen now steers too.
- **Tilt restarts itself** if the phone's motion sensor goes quiet.
- **The box ahead of your target is exact now,** also when the target is turning or you are closing in on it. Well-aimed
  shots land about half again as often. It is green while your shots bend, whether you have missiles or not, and its middle fills in
  when a shot should land. It is amber when a hull or a rock is in the way.
- **Enemy missiles steer properly.** Unless fired at you head on, they used to sail past even if you flew dead straight.
  Now flying straight gets you hit from any side. A roll still always works, and a hard turn with BOOST beats at least half of them.
- **Cover breaks locks.** A rock, a hull, a wreck or a hill between you and your target breaks the missile lock and the gun
  assist at once, and BLOCKED shows under the target. Enemies can't lock on to you through cover either.
- **Around a dreadnought,** parts on the far side no longer take the target from the ones you can hit.
- **Out of missiles,** the time to the next one shows under your target. Without a missile there is nothing to lock.
- **Fewer missiles, and they come back.** 4 homing missiles per pylon in place of 20, 2 anti-matter in place of 6, and 2
  torpedoes in place of 4. Used ones return one at a time: every 10 seconds, 20 for anti-matter and 15 for torpedoes. The
  ring on the missile button shows the next one, and a kill gives you one right away.
- The Computer module widens the gun assist. Its "better lead marker" never did much.
- Multiplayer needs 0.14.0 on every phone.

## 0.13.0

- **A calmer pace, closer to StarPagga.** Measured against footage of the original, our ships turned almost twice as
  fast as its hardest steady turns. Everything now flies 30% slower and turns 35% slower, so your aim, the width of
  your turns and how far you tilt or push the stick stay as they were. Shots and missiles slowed down by the same share.
- **Boost adds 45%** to your speed and no longer 65%.
- Missions start with the two sides a little closer together, so the first shots come about as soon as before.
- The breaks between missile locks grew to match: 25 seconds on Cadet, 16 on Pilot, 9 on Ace.
- Multiplayer needs 0.13.0 on every phone.

## 0.12.1

- **Enemies take turns.** Every Hollow pilot in range used to lock on to you at once, in under a second, and start over
  the moment you shook one off. Now only one at a time may go for a lock, it takes them longer, and after a missile, a
  roll or a broken lock nobody tries again for a while: 18 seconds on Cadet, 11 on Pilot, 6 on Ace.
- **You can outfly a missile.** Turning hard as it closes in gets you clear some of the time, turning hard with BOOST
  most of the time, and one that flies past you is gone for good. Before, only a roll helped.
- **Three rolls** in place of two, and they come back in 7 seconds instead of 9.
- **Fewer guns on you at once:** one enemy on Cadet, two on Pilot, three on Ace. The rest look for someone else.
- All of this is about computer pilots against people. Your own lock and missiles are unchanged, and so are matches
  between people.

## 0.12.0

- **The ship no longer flips by itself.** Two bugs caused it. With tilt controls, the phone buzzing when you were hit
  could be taken for you shaking it, which set off a barrel roll and spent one. And touching a wall, a rock or a hull
  threw the nose around by up to 20 degrees at once, again on every bounce. The game now ignores its own vibration, and
  a knock turns you smoothly along the surface. Barrel rolls when you ask for one, and free rolling in Fighter flight,
  are as before.
- **Settings has a SHAKE TO ROLL switch** next to the sensitivity.
- **Dreadnoughts are two and a half times the size,** almost 1.2 kilometers from the jaws to the engines, with a trench
  over 100 meters wide.
- **They are rebuilt in far more detail:** machinery over every deck and wall, lit windows, armor seams, gun decks along
  the flanks, a hangar under the belly, fighters parked in the side bays, two smaller towers, dishes, and a great gun
  under the bow. They carry fourteen flak turrets, which turn to follow you.
- **In survival they jump in,** out of a flash of light, wherever there is the most room.
- **New planets.** The mission map had flat circles for planets. It now has real ones: Earth, the Moon, Mars, Saturn
  with its rings and their shadow, Titan and two worlds further out, and none of them sits behind a button any more.
  The Earth, Moon and Saturn you fly past are redone the same way, sharp at any resolution, and the Moon over the
  shipyard is lit.
- **New transports.** The freighters in Convoy Home have a cockpit, a long frame hung with containers and fuel tanks,
  and four engines, and they fly nose first.
- **New frigates, generators, turrets and citadel,** in the style of the dreadnought. Cranes, half-built ships and
  habitats float around the shipyard where there used to be girders and boxes.
- **What looks solid is solid.** You collided with an invisible ball inside the citadel, its forts, transports, frigates,
  generators and shipyard pieces, so you could fly through their corners and spires, and shots stopped in empty space
  beside them. All of them now have shapes that follow the model, and so do the dreadnought's spires and wingtips.
- **Crashing matters.** Flying straight into something big stops you and costs more the faster you go: under half of a
  full ship at cruising speed, and up to all of it at full boost. Brushing along a wall still costs next to nothing.
- **You hear a lock coming.** While an enemy closes a missile lock on you there are low blips that speed up, a bar under
  the reticle and an arrow toward whoever it is. They stop the moment you break away. Until now the first warning came
  when the missile was already on its way.
- **Heart of the Citadel is a mission now** and not a single volley. Six turrets on the forts hold a shield around the
  core, and all of them have to go before you can touch it.
- The last two drones in Dogfighting carry missiles, so the lesson about breaking locks has something to break.
- Turrets at the citadel stand on the roofs of the forts and no longer float beside them.
- The kill cam no longer cuts from a dreadnought blowing up to somebody caught in the blast.
- Multiplayer needs 0.12.0 on every phone, because the dreadnought changed shape.

## 0.11.1

- **King of the Hill:** you come back after being shot down. In 0.11.0 one death took you out for the rest of the match.
- **A tied match is a draw.** Before, blue won every tie.
- **The mission map no longer covers its own back button.** For anyone who had finished the first fourteen missions,
  the map opened with a mission sitting on top of the back button and the title. The map now scrolls sideways only,
  and the back button on every screen answers to the whole corner.
- **Quieter menu sounds.** A tap is now a soft, low tock in place of a sharp click, at half the volume. Buttons that
  start something play two soft notes, and no longer play the tap on top of them.
- **Pausing is quiet.** The engine, lock tones and missile alarm used to keep going behind the pause menu, and radio
  messages ran out unread.
- **Ships left** are shown at the top in missions and survival, along with the enemies left in a wave.
- **RESTART** in the pause menu and **PLAY AGAIN** after a bot battle. Quitting takes you back to where you picked the
  match, and quitting a survival run still saves your best wave.
- **After a match,** the buttons ignore thumbs that are still flying, Android's back button works, and guests can leave
  without waiting for the host.
- **Kill cam:** it stays on the ship you shot down when something else blows up, and names the right one.
- **Tablets and open foldables** get a layout that fits. Unfolding a phone or changing its text size no longer restarts
  the game.
- **Multiplayer:** joining a phone that doesn't answer gives up after 12 seconds and says why, where it used to show
  CONNECTING forever. Guests now hear when a dreadnought arrives.
- **Sound** comes back by itself if the audio output changes.
- **Updates:** a failed download is always reported, and the installer popup can be closed.
- Settings has a vibration switch, and Bot Battle shows the difficulty.
- Small buttons at the top of the flight display are easier to hit, messages there no longer print over each other, and
  menu text is easier to read over the planet.

## 0.11.0

- **Dreadnoughts.** A Hollow warship almost five hundred meters long, with ten flak turrets. Two jaws reach out ahead
  of its bow, a crowned tower stands over the stern, and a trench runs down its back under a row of ribs, along the
  ship's spine, to the reactor. Shoot off its three engines and the shield around the reactor drops. Two new
  missions, Flagship and Shadow over Titan, are built around one.
- **Every ship is redesigned.** None of them is shaped like an airplane any more.
  - The Dart is a needle of a cockpit in front of one great engine, with three fins.
  - The Talon is a cockpit pod set back between two booms, each with a missile launcher at the front and an engine
    at the back. Its wings sweep forward.
  - The Broadside is an armored wedge under bent wings, with two heavy cannons at each bend.
  - The Bulwark is three overlapping shells of armor with a shield emitter ring held out on each side.
  - The Hollow drone is an eye gripped by three claws, the raider has jaws that reach past its nose, and the hunter
    has more blades.
  - Hulls have sharp edges, panel lines, painted bands, intakes, vents and guns you can see.
- Shots now leave the gun barrels on each ship, one barrel after the other.
- **Survival upgrades.** After each wave you get a quarter of your hull back and choose one of three upgrades: faster
  or harder guns, more hull, missiles in pairs and so on. A dreadnought joins every fifth wave. The game remembers
  the furthest wave you've reached.
- **Daily patrol.** A new mission every day with a twist, such as no shields or a borrowed ship. It is the same on
  every phone, so you can compare scores. One ship, one life, as many tries as you like.
- **Wing orders.** Tap WING to have your wingmen attack your target, cover you or form up.
- **King of the Hill and Duel,** alone or with friends.
- **Kill cam.** The game slows down when you bring down an ace or a dreadnought, and when the match is decided. If
  you're shot down you see how it happened while you wait. Tap to skip it, or turn it off in Settings.
- **Controls:**
  - BOOST is on the left with tilt controls, so you can boost and fire together. Tap it and it keeps running, or hold
    it as before.
  - A button stays pressed when your thumb drifts off its edge, and a thumb on the stick or the speed gauge no
    longer sets off a button it slides over.
  - ROLL or a missile pressed a moment too early goes off as soon as it can, instead of doing nothing.
  - The stick no longer jerks the ship when you touch down near the edge of the screen.
  - Tilt works lying on your back, feels the same on every phone, and starts from however you hold the phone when
    you leave the pause menu. CENTER now also resets left and right.
  - Shaking to roll takes a real back-and-forth shake. One hard turn doesn't set it off.
  - Android's back swipe no longer interrupts a flight, and buttons can't get stuck when Android takes over the screen.
- Missile lock time and tilt sensitivity haven't changed.
- Multiplayer needs 0.11.0 on every phone.

## 0.10.0

- **New music.** Nine pieces in place of the single loop: a title theme, hangar, briefing, four battle pieces for
  different arenas, a fanfare for a win and a quiet piece for a loss. Each has a melody, bass, arpeggio and drums.
  The mood is dark and tense: minor keys, low leads and bass that holds its ground.
- **New sound effects.** All of them are rebuilt to hit harder: a sharp start, a gritty body and a tail, with far more
  of their energy where a phone speaker can play it.
- **A sound for everything you do.** There are 36 now, up from 17. Shots landing on a shield zap and on a hull crunch,
  and the same goes for hits on you. Your shield going down, coming back and being refilled each have a sound, as do
  bumping into things, shots that just miss, boost running out, the cloak, torpedoes, your ship dying and coming back,
  the hull alarm, the zone edge, the radio, and pressing ROLL or the missile button when it can't do anything.
- Enemy guns sound different by ship: drones high, hunters and aces low, turrets lowest. Kills in a row ring higher,
  lock pips climb as the lock closes, and explosions push the music down for a moment.
- **Battle music follows the fight.** It starts with a few instruments and adds bass, drums and the lead as enemies
  close in or a missile chases you. An enemy ace or a badly damaged ship adds an edge.
- The music is muffled behind the pause menu, and pieces fade into each other.
- **The edge of the combat zone makes sense.** The grid now shows on the ceiling and floor as well as the four
  walls, from twice as far away, and turns amber as you close on it. A warning gives the distance before you reach
  the edge, and an arrow points back to the middle. Before, flying up or down out of the zone turned you around
  with no grid in front of you.
- **The edge no longer takes the controls.** Past it the ship is pulled back toward the middle, harder the further out
  you go, and you keep steering the whole time.
- **Ships have new names.** Scout is now Dart, Avenger is Talon, Battlestar is Broadside and Resilient is Bulwark.
  Your loadouts carry over.
- **Paint.** Six paint jobs to earn with campaign medals: 1 point for bronze, 2 for silver, 3 for gold. Medals you
  already have count. The briefing shows what each medal needs.
- **Tutorials cover boost, rolls and the zone edge.**
- **Music test** in Settings plays all nine pieces.
- The flight display has a dark backing over Titan, where it used to fade into the sky, and the kill banner no longer covers
  your ship.
- Multiplayer needs 0.10.0 on every phone.
- **New website.** It is built from the game's own menu parts: cut-corner plates, rows, and the game's lettering.

## 0.9.0

- **New ships.** All seven keep their shapes but are rebuilt as solid models: thick wings, canopies, intakes,
  guns, missiles, clean paint, lit trim and smoother shading. The Avenger is now a cockpit pod between two engine
  booms.
- **Ring exhaust.** Engines leave a trail of glowing rings that shrink as they go. The trail gets longer and
  brighter with the throttle.
- **New sound.** Every effect and the music are redone to be softer and rounder, and sound is now in stereo:
  shots and explosions come from the side they happen on.
- **New engine sound.** A deep, smooth thrum that rises and throbs faster as you speed up, with a thump and a
  roar when the afterburner lights.
- **Invert either direction.** Up/down and left/right can each be inverted, separately for tilt and for the
  touch stick, in Settings or from the pause menu.
- **Boost for every ship.** A BOOST button gives a burst of speed that recharges. The afterburner module doubles it.
- **Barrel roll.** EVADE is now ROLL: a quick roll that slides you sideways, shakes off missiles and breaks locks.
  Rolls recharge instead of running out.
- **Kills pay.** Destroying an enemy restores shield, missiles and boost, more for kills in a row.
- **Hit feedback.** Ticks around the crosshair and a sound when your shots land, and a banner on a kill.
- **Smarter enemies.** They fly in pairs, jink when hit, break away when you sit on their tail, and roll away from
  some missiles. Later missions end with a named ace.
- **Flatter menus.** Cut-corner plates and hairlines in place of the rounded, glowing buttons.
- **New flight display.** Shield, hull, boost and rolls are arcs around the reticle. Slimmer gauge, radar and
  buttons, health bars on your target, and a new cockpit with a lit instrument panel.
- **Touch stick fixes.** Full deflection is always reachable (the stick no longer starts half off the screen), the
  base follows your thumb, a resting finger is picked up, and sensitivity changes the travel instead of capping
  the turn. Turns no longer slow down when the nose is pointing steeply up or down.
- **Callsign.** The game asks for one the first time it opens.
- Missiles leave a joined-up smoke trail.
- Multiplayer needs 0.9.0 on every phone.

## 0.8.0

The first public release.

- **Built-in updates.** When the game opens it checks GitHub for a newer version, shows what changed and
  installs it if you say so. You can turn the check off, or check by hand, in Settings.
- **Finding nearby phones:** on Android 12 and newer the game may never have asked for the location permission
  that Wi-Fi Direct needs. Now it does.
- Settings now shows the installed version and links to Ko-fi.
- **Test builds install separately.** The app has a new ID and signing key, so 0.7.0 and older can't be
  updated to this one. Uninstall the old one when you're ready; its medals and loadouts don't carry over.

## 0.7.0

- **Smooth on fast screens.** The game asks for the display's highest refresh rate and draws in between its
  own 60 steps per second. Settings can hold it at 60 to save battery.

## 0.6.0

- New models for all four ships and the three enemy types.
- New look for the menus and the flight display.

## 0.5.0

- Four ships, each of which can fly as an interceptor or a fighter.
- A mission map you drag around, with free flight and two tutorials.
- Mission openings, radio messages from your commander, and awards.

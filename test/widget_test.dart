import 'package:bookverse/app/app.dart';
import 'package:bookverse/app/router.dart';
import 'package:bookverse/core/theme/app_theme.dart';
import 'package:bookverse/features/settings/application/reduce_effects_provider.dart';
import 'package:bookverse/shared/widgets/app_card.dart';
import 'package:bookverse/shared/widgets/glass_container.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  setUp(() {
    SharedPreferences.setMockInitialValues(<String, Object>{});
    appRouter.go('/');
  });

  testWidgets('renders the themed home screen and reusable widgets', (
    WidgetTester tester,
  ) async {
    await _pumpBookVerse(tester);

    expect(find.text('Home'), findsWidgets);
    expect(find.text('Find a story worth staying for.'), findsOneWidget);
    expect(find.byType(AppCard), findsWidgets);
    expect(find.byType(GlassContainer), findsWidgets);
    expect(find.text('CONTINUE READING'), findsOneWidget);
  });

  testWidgets('drawer closes from outside tap and Android back', (
    WidgetTester tester,
  ) async {
    await _pumpBookVerse(tester);

    await tester.tap(find.byTooltip('Open menu'));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey<String>('drawer-Home')), findsOneWidget);

    await tester.tapAt(const Offset(750, 300));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey<String>('drawer-Home')), findsNothing);

    await tester.tap(find.byTooltip('Open menu'));
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey<String>('drawer-Home')), findsOneWidget);
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.byKey(const ValueKey<String>('drawer-Home')), findsNothing);
  });

  testWidgets('every drawer item navigates to its placeholder route', (
    WidgetTester tester,
  ) async {
    const List<(String, String)> destinations = <(String, String)>[
      ('Home', '/'),
      ('Discover', '/discover'),
      ('My Library', '/library'),
      ('Downloads', '/downloads'),
      ('Bookmarks', '/library/bookmarks'),
      ('Reading History', '/library/history'),
      ('Reading Lists', '/library/lists'),
      ('Achievements', '/achievements'),
      ('Settings', '/settings'),
      ('Help and Support', '/help'),
      ('About', '/about'),
      ('Share', '/share'),
      ('Rate Us', '/rate-us'),
    ];

    await _pumpBookVerse(tester);

    for (final (String title, String location) in destinations) {
      await tester.tap(find.byTooltip('Open menu'));
      await tester.pumpAndSettle();
      final Finder drawerScrollable = find.descendant(
        of: find.byKey(const ValueKey<String>('drawer-destinations')),
        matching: find.byType(Scrollable),
      );
      await tester.drag(drawerScrollable, const Offset(0, 1000));
      await tester.pumpAndSettle();
      final Finder destination = find.byKey(ValueKey<String>('drawer-$title'));
      await tester.scrollUntilVisible(
        destination,
        240,
        scrollable: drawerScrollable,
      );
      await tester.ensureVisible(destination);
      await tester.pumpAndSettle();
      await tester.tap(destination);
      await tester.pumpAndSettle();
      expect(
        appRouter.routeInformationProvider.value.uri.path,
        location,
        reason: '$title should navigate to $location',
      );
      expect(find.byKey(const ValueKey<String>('drawer-Home')), findsNothing);
      if (title == 'Downloads') {
        expect(find.text('Downloaded'), findsOneWidget);
      }
      if (title == 'Achievements' ||
          title == 'Help and Support' ||
          title == 'About') {
        expect(find.text('Coming soon'), findsOneWidget);
      }
      if (title == 'Share' || title == 'Rate Us') {
        expect(find.textContaining('STUB'), findsWidgets);
      }
      appRouter.go('/');
      await tester.pumpAndSettle();
    }
  });

  testWidgets('bottom navigation selects tabs and back returns to Home', (
    WidgetTester tester,
  ) async {
    await _pumpBookVerse(tester);

    for (final (String tab, String location, int index)
        in <(String, String, int)>[
          ('Discover', '/discover', 1),
          ('Library', '/library', 2),
          ('Settings', '/settings', 3),
        ]) {
      await tester.tap(find.byKey(ValueKey<String>('bottom-nav-$tab')));
      await tester.pumpAndSettle();
      expect(appRouter.routeInformationProvider.value.uri.path, location);
      expect(
        tester.widget<NavigationBar>(find.byType(NavigationBar)).selectedIndex,
        index,
      );
    }

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(appRouter.routeInformationProvider.value.uri.path, '/');
    expect(
      tester.widget<NavigationBar>(find.byType(NavigationBar)).selectedIndex,
      0,
    );
  });

  testWidgets('Reduce effects persists and removes BackdropFilter', (
    WidgetTester tester,
  ) async {
    appRouter.go('/settings');
    await _pumpBookVerse(tester);

    expect(find.byType(BackdropFilter), findsWidgets);
    await tester.tap(find.text('Reduce effects'));
    await tester.pumpAndSettle();

    final SharedPreferences preferences = await SharedPreferences.getInstance();
    expect(preferences.getBool('reduce_effects'), isTrue);
    expect(find.byType(BackdropFilter), findsNothing);

    final ProviderContainer restoredContainer = ProviderContainer();
    addTearDown(restoredContainer.dispose);
    expect(await restoredContainer.read(reduceEffectsProvider.future), isTrue);
    expect(find.byType(BackdropFilter), findsNothing);

    await tester.tap(find.text('Reduce effects'));
    await tester.pumpAndSettle();
    expect(preferences.getBool('reduce_effects'), isFalse);
    expect(find.byType(BackdropFilter), findsWidgets);
  });

  testWidgets('GlassContainer respects system reduced motion', (
    WidgetTester tester,
  ) async {
    await tester.pumpWidget(
      ProviderScope(
        child: MaterialApp(
          theme: appTheme,
          home: const MediaQuery(
            data: MediaQueryData(disableAnimations: true),
            child: Scaffold(
              body: GlassContainer(child: Text('Reduced motion surface')),
            ),
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Reduced motion surface'), findsOneWidget);
    expect(find.byType(BackdropFilter), findsNothing);
  });

  testWidgets('bottom tab selection survives a layout size change', (
    WidgetTester tester,
  ) async {
    await _pumpBookVerse(tester);
    await tester.tap(find.byKey(const ValueKey<String>('bottom-nav-Library')));
    await tester.pumpAndSettle();
    await tester.binding.setSurfaceSize(const Size(640, 800));
    await tester.pumpAndSettle();

    expect(appRouter.routeInformationProvider.value.uri.path, '/library');
    expect(
      tester.widget<NavigationBar>(find.byType(NavigationBar)).selectedIndex,
      2,
    );
    await tester.binding.setSurfaceSize(null);
  });
}

Future<void> _pumpBookVerse(WidgetTester tester) async {
  await tester.pumpWidget(const ProviderScope(child: BookVerseApp()));
  await tester.pumpAndSettle();
}

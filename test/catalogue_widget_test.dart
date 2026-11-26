import 'package:bookverse/app/app.dart';
import 'package:bookverse/app/router.dart';
import 'package:bookverse/features/catalogue/application/catalogue_providers.dart';
import 'package:bookverse/shared/widgets/empty_state.dart';
import 'package:bookverse/shared/widgets/error_state.dart';
import 'package:bookverse/shared/widgets/loading_skeleton.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  setUp(() {
    SharedPreferences.setMockInitialValues(<String, Object>{});
    appRouter.go('/');
  });

  testWidgets('Home renders all forced catalogue states', (
    WidgetTester tester,
  ) async {
    final ProviderContainer container = ProviderContainer();
    addTearDown(container.dispose);
    await _pumpBookVerse(tester, container);

    expect(find.text('Find a story worth staying for.'), findsOneWidget);
    final Finder homeScrollable = find.byType(Scrollable).first;
    for (final String shelf in <String>[
      'Recently Added',
      'Urdu Classics',
      'Free English Novels',
    ]) {
      await tester.scrollUntilVisible(
        find.text(shelf),
        180,
        scrollable: homeScrollable,
      );
      expect(find.text(shelf), findsOneWidget);
    }
    await tester.drag(homeScrollable, const Offset(0, 1600));
    await tester.pumpAndSettle();

    final CatalogueDebugController debug = container.read(
      catalogueDebugProvider.notifier,
    );
    debug.select(CatalogueDebugState.loading);
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.byType(LoadingSkeleton),
      160,
      scrollable: homeScrollable,
    );
    expect(find.byType(LoadingSkeleton), findsOneWidget);

    debug.select(CatalogueDebugState.empty);
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('No books to show'),
      160,
      scrollable: homeScrollable,
    );
    expect(find.text('No books to show'), findsOneWidget);
    expect(find.byType(EmptyState), findsWidgets);

    debug.select(CatalogueDebugState.error);
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('Could not load the catalogue'),
      160,
      scrollable: homeScrollable,
    );
    expect(find.text('Could not load the catalogue'), findsOneWidget);
    expect(find.byType(ErrorState), findsOneWidget);
    expect(find.text('Retry'), findsOneWidget);

    debug.select(CatalogueDebugState.offline);
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('Offline simulation · showing MOCK fixtures'),
      160,
      scrollable: homeScrollable,
    );
    expect(
      find.text('Offline simulation · showing MOCK fixtures'),
      findsOneWidget,
    );
  });

  testWidgets(
    'Discover supports loading, empty, error, offline, filters, and paging',
    (WidgetTester tester) async {
      final ProviderContainer container = ProviderContainer();
      addTearDown(container.dispose);
      await _pumpBookVerse(tester, container);
      await tester.tap(
        find.byKey(const ValueKey<String>('bottom-nav-Discover')),
      );
      await tester.pumpAndSettle();

      expect(
        find.byKey(const ValueKey<String>('discover-search')),
        findsOneWidget,
      );
      expect(find.text('Page 1 · 8 results'), findsOneWidget);

      final CatalogueDebugController debug = container.read(
        catalogueDebugProvider.notifier,
      );
      debug.select(CatalogueDebugState.loading);
      await tester.pumpAndSettle();
      expect(find.byType(LoadingSkeleton), findsOneWidget);

      debug.select(CatalogueDebugState.empty);
      await tester.pumpAndSettle();
      expect(find.text('No matching books'), findsOneWidget);

      debug.select(CatalogueDebugState.error);
      await tester.pumpAndSettle();
      expect(find.text('Search is unavailable'), findsOneWidget);
      expect(find.text('Retry'), findsOneWidget);

      debug.select(CatalogueDebugState.offline);
      await tester.pumpAndSettle();
      expect(
        find.text('Offline simulation · showing MOCK fixtures'),
        findsOneWidget,
      );

      debug.select(CatalogueDebugState.automatic);
      await tester.pumpAndSettle();
      await tester.tap(find.byTooltip('Next page'));
      await tester.pumpAndSettle();
      expect(find.text('Page 2 · 8 results'), findsOneWidget);
      await tester.tap(find.byTooltip('Previous page'));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const ValueKey<String>('filter-language')));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Urdu').last);
      await tester.pumpAndSettle();
      expect(find.text('Page 1 · 4 results'), findsOneWidget);
    },
  );

  testWidgets('Discover search updates after the 300 ms debounce', (
    WidgetTester tester,
  ) async {
    final ProviderContainer container = ProviderContainer();
    addTearDown(container.dispose);
    await _pumpBookVerse(tester, container);
    await tester.tap(find.byKey(const ValueKey<String>('bottom-nav-Discover')));
    await tester.pumpAndSettle();

    await tester.enterText(
      find.byKey(const ValueKey<String>('discover-search')),
      'Sample Book 8',
    );
    await tester.pump(const Duration(milliseconds: 299));
    expect(container.read(searchControllerProvider).query, isEmpty);

    await tester.pump(const Duration(milliseconds: 1));
    await tester.pumpAndSettle();
    expect(container.read(searchControllerProvider).query, 'Sample Book 8');
    expect(find.text('Sample Book 8'), findsWidgets);
    expect(find.text('Page 1 · 1 results'), findsOneWidget);
  });

  testWidgets('Book Details shows metadata and a labeled STUB action', (
    WidgetTester tester,
  ) async {
    final ProviderContainer container = ProviderContainer();
    addTearDown(container.dispose);
    appRouter.go('/book/sample-1');
    await _pumpBookVerse(tester, container);

    expect(find.text('Sample Book 1'), findsOneWidget);
    final Finder detailsScrollable = find.byType(Scrollable).first;
    await tester.scrollUntilVisible(
      find.text('License and attribution'),
      180,
      scrollable: detailsScrollable,
    );
    expect(find.text('License and attribution'), findsOneWidget);
    expect(
      find.text('MOCK source — TODO: replace with a verified catalogue source'),
      findsOneWidget,
    );
    expect(find.textContaining('MOCK — no real permission'), findsOneWidget);
    await tester.ensureVisible(find.text('Download'));
    await tester.pumpAndSettle();

    await tester.tap(find.text('Download'));
    await tester.pumpAndSettle();
    expect(
      find.text('STUB TODO: Implement download and reading in a later phase.'),
      findsOneWidget,
    );

    container
        .read(catalogueDebugProvider.notifier)
        .select(CatalogueDebugState.offline);
    await tester.pumpAndSettle();
    await tester.drag(detailsScrollable, const Offset(0, 1200));
    await tester.pumpAndSettle();
    expect(
      find.text('Offline simulation · showing MOCK details'),
      findsOneWidget,
    );
  });
}

Future<void> _pumpBookVerse(
  WidgetTester tester,
  ProviderContainer container,
) async {
  await tester.pumpWidget(
    UncontrolledProviderScope(
      container: container,
      child: const BookVerseApp(),
    ),
  );
  await tester.pumpAndSettle();
}

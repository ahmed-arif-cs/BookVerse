import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../features/book_details/presentation/book_details_screen.dart';
import '../features/reader/presentation/reader_screen.dart';
import '../features/discover/presentation/discover_screen.dart';
import '../features/home/presentation/home_screen.dart';
import '../features/library/presentation/library_screen.dart';
import '../features/settings/presentation/settings_screen.dart';
import '../shared/widgets/feature_placeholder_screen.dart';
import 'app_shell.dart';

final GoRouter appRouter = GoRouter(
  initialLocation: '/',
  routes: <RouteBase>[
    StatefulShellRoute.indexedStack(
      builder: (
        BuildContext context,
        GoRouterState state,
        StatefulNavigationShell navigationShell,
      ) => AppShell(navigationShell: navigationShell),
      branches: <StatefulShellBranch>[
        StatefulShellBranch(
          routes: <RouteBase>[
            GoRoute(
              path: '/',
              builder: (BuildContext context, GoRouterState state) =>
                  const HomeScreen(),
              routes: <RouteBase>[
                GoRoute(
                  path: 'book/:bookId',
                  builder: (BuildContext context, GoRouterState state) =>
                      BookDetailsScreen(
                        bookId: state.pathParameters['bookId']!,
                      ),
                ),
                GoRoute(
                  path: 'reader/:bookId',
                  builder: (BuildContext context, GoRouterState state) =>
                      ReaderScreen(
                        bookId: state.pathParameters['bookId']!,
                        initialLocation: state.extra as String?,
                      ),
                ),
                GoRoute(
                  path: 'downloads',
                  builder: (BuildContext context, GoRouterState state) =>
                      const LibraryScreen(),
                ),
                GoRoute(
                  path: 'achievements',
                  builder: (BuildContext context, GoRouterState state) =>
                      const FeaturePlaceholderScreen(title: 'Achievements'),
                ),
                GoRoute(
                  path: 'help',
                  builder: (BuildContext context, GoRouterState state) =>
                      const FeaturePlaceholderScreen(title: 'Help and Support'),
                ),
                GoRoute(
                  path: 'about',
                  builder: (BuildContext context, GoRouterState state) =>
                      const FeaturePlaceholderScreen(title: 'About'),
                ),
                GoRoute(
                  path: 'share',
                  builder: (BuildContext context, GoRouterState state) =>
                      const FeaturePlaceholderScreen(
                        title: 'Share',
                        isStub: true,
                      ),
                ),
                GoRoute(
                  path: 'rate-us',
                  builder: (BuildContext context, GoRouterState state) =>
                      const FeaturePlaceholderScreen(
                        title: 'Rate Us',
                        isStub: true,
                      ),
                ),
              ],
            ),
          ],
        ),
        StatefulShellBranch(
          routes: <RouteBase>[
            GoRoute(
              path: '/discover',
              builder: (BuildContext context, GoRouterState state) =>
                  const DiscoverScreen(),
            ),
          ],
        ),
        StatefulShellBranch(
          routes: <RouteBase>[
            GoRoute(
              path: '/library',
              builder: (BuildContext context, GoRouterState state) =>
                  const LibraryScreen(),
              routes: <RouteBase>[
                GoRoute(
                  path: 'bookmarks',
                  builder: (BuildContext context, GoRouterState state) =>
                      const LibraryScreen(initialTabIndex: 1),
                ),
                GoRoute(
                  path: 'history',
                  builder: (BuildContext context, GoRouterState state) =>
                      const LibraryScreen(initialTabIndex: 2),
                ),
                GoRoute(
                  path: 'lists',
                  builder: (BuildContext context, GoRouterState state) =>
                      const LibraryScreen(initialTabIndex: 3),
                ),
              ],
            ),
          ],
        ),
        StatefulShellBranch(
          routes: <RouteBase>[
            GoRoute(
              path: '/settings',
              builder: (BuildContext context, GoRouterState state) =>
                  const SettingsScreen(),
            ),
          ],
        ),
      ],
    ),
  ],
);

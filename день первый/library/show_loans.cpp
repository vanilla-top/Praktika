#include "library.h"
#include <iostream>
#include <map>

void Library::show_loans() const {
    std::map<std::string, std::vector<std::size_t>> loans;
    for (std::size_t i = 0; i < books.size(); ++i) {
        if (!books[i].reader.empty())
            loans[books[i].reader].push_back(i);
    }
    if (loans.empty()) std::cout << "Все книги в библиотеке.\n";
    for (const auto& [reader, ids] : loans) {
        std::cout << reader << ":\n";
        for (auto i : ids)
            std::cout << "  №" << i + 1 << " " << books[i].title
                      << " — " << books[i].author << '\n';
    }
}
